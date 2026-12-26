use std::{
    collections::BTreeMap,
    path::{Path, PathBuf},
    process::{ExitStatus, Stdio},
    sync::Arc,
};

use anyhow::{Context, Result};
use blockwright::{
    config::{load_config, GameConfig, InstanceRole},
    engine::{prepare_launch, LaunchOptions, LaunchPlan},
    platform::process::ProcessTree,
    registry,
    trace::TraceSink,
};
use serde_json::json;
use tokio::{
    io::{AsyncBufReadExt, AsyncRead, BufReader},
    net::TcpListener,
    process::{Child, Command},
    sync::Mutex,
    task::JoinHandle,
    time::{sleep, timeout, Duration},
};

use super::control::AgentControlHandle;
use super::types::{
    InstanceCloseParams, InstanceCloseResult, InstanceLaunchParams, InstanceLaunchResult,
};
use super::SharedInstances;
use crate::common::validate_java_runtime;

pub(crate) struct RunningInstance {
    pub(crate) plan: Arc<LaunchPlan>,
    instance_lock: Option<std::fs::File>,
    pub(crate) sink: TraceSink,

    pub(crate) child: Option<Arc<Mutex<Child>>>,
    pub(crate) process_group_id: Option<u32>,
    pub(crate) process_tree: Option<ProcessTree>,
    pub(crate) exit_watch_task: Option<JoinHandle<()>>,
    pub(crate) control: AgentControlHandle,
    pub(crate) control_task: Option<JoinHandle<()>>,
    pub(crate) stdout_task: Option<JoinHandle<Result<()>>>,
    pub(crate) stderr_task: Option<JoinHandle<Result<()>>>,
    pub(crate) config_path: PathBuf,
    /// Leave the instance dir in place on close; a failed instance always keeps it.
    pub(crate) keep_instance_dir: bool,
    /// When the game was spawned; crash evidence older than this belongs to an earlier run.
    pub(crate) started: std::time::SystemTime,
}

impl Drop for RunningInstance {
    fn drop(&mut self) {
        // JoinHandle's ordinary Drop detaches. Cancellation before registration
        // and failed closes must also release listeners, pipes and child owners.
        if let Some(task) = &self.exit_watch_task {
            task.abort();
        }
        if let Some(task) = &self.control_task {
            task.abort();
        }
        if let Some(task) = &self.stdout_task {
            task.abort();
        }
        if let Some(task) = &self.stderr_task {
            task.abort();
        }
    }
}

pub(crate) async fn launch(
    params: InstanceLaunchParams,
    instances: SharedInstances,
    loader: blockwright::config::Loader,
) -> Result<InstanceLaunchResult> {
    let config_path = params
        .config
        .clone()
        .unwrap_or_else(|| PathBuf::from("blockwright.toml"));
    let mut loaded = load_config(&config_path)?;

    anyhow::ensure!(
        loaded.config.game.loader == loader,
        "{}.launch requires a [{}] configuration",
        loader.id(),
        loader.id()
    );
    if loaded.config.game.minecraft_version == "latest"
        || loaded.config.game.loader_version == "latest"
    {
        let game = &mut loaded.config.game;
        let resolved = blockwright::loader::resolve_versions(game).await?;
        game.minecraft_version = resolved.minecraft_version;
        game.loader_version = resolved.loader_version;
    }
    apply_auto_connect(
        params.role,
        params.server_id.as_deref(),
        &mut loaded.config.game,
        &instances,
    )
    .await?;

    let trace_path = params.trace.as_ref().map(|path| loaded.resolve_path(path));
    let control_listener = TcpListener::bind("127.0.0.1:0")
        .await
        .context("failed to bind local control endpoint")?;
    let control_endpoint = control_listener
        .local_addr()
        .context("failed to read control endpoint address")?
        .to_string();

    let (plan, launch_lock) = prepare_launch(
        &loaded,
        LaunchOptions {
            role: params.role,
            instance_name: params.instance,
            trace_path,
            control_endpoint: Some(control_endpoint),
            agent_mod_path: match params.agent_mods {
                Some(mut agents) => agents.remove(&loaded.config.game.minecraft_version),
                None => params.agent_mod,
            },
            reuse_instance_dir: params.reuse_instance_dir,
            keep_instance_dir: params.keep_instance_dir,
            start_frozen: params.start_frozen,
        },
    )
    .await?;

    validate_java_runtime(&plan.command, plan.requirements.minimum_java).await?;

    let plan = Arc::new(plan);
    let mut running = spawn_plan(plan.clone(), control_listener, config_path).await?;
    running.keep_instance_dir = params.keep_instance_dir;
    register_instance(&running);
    running.instance_lock = Some(launch_lock.into_instance_lock());
    let result = InstanceLaunchResult::from_plan(&plan);
    instances
        .lock()
        .await
        .insert(plan.instance_id.clone(), running);

    Ok(result)
}

async fn spawn_plan(
    plan: Arc<LaunchPlan>,
    control_listener: TcpListener,
    config_path: PathBuf,
) -> Result<RunningInstance> {
    let sink = TraceSink::create(&plan.trace_path, &plan.instance_id)?;
    sink.write(
        "driver",
        "lifecycle.launch.plan",
        serde_json::to_value(&*plan).context("failed to serialize launch plan")?,
    )?;
    for warning in &plan.warnings {
        sink.write("driver", "lifecycle.warning", json!({ "message": warning }))?;
    }

    sink.write(
        "process",
        "process.spawn",
        json!({
            "command": plan.command,
            "args": plan.args,
            "cwd": plan.cwd,
            "env": plan.env,
        }),
    )?;

    let spawned = spawn_plan_child(&plan, &plan.env, &sink).await?;
    // The bound listener already accepts TCP handshakes via its backlog. Start
    // its task only after spawning succeeds, so a failed spawn cannot detach it.
    let (control, control_task) = AgentControlHandle::spawn(control_listener, sink.clone());
    let SpawnedChild {
        child,
        process_group_id,
        process_tree,
        started,
        exit_watch_task,
        stdout_task,
        stderr_task,
    } = spawned;

    Ok(RunningInstance {
        instance_lock: None,
        plan,
        sink,
        child: Some(child),
        process_group_id,
        process_tree: Some(process_tree),
        exit_watch_task: Some(exit_watch_task),
        control,
        control_task: Some(control_task),
        stdout_task: Some(stdout_task),
        stderr_task: Some(stderr_task),
        config_path,
        keep_instance_dir: false,
        started,
    })
}

pub(crate) struct SpawnedChild {
    pub(crate) child: Arc<Mutex<Child>>,
    pub(crate) process_group_id: Option<u32>,
    pub(crate) process_tree: ProcessTree,
    pub(crate) started: std::time::SystemTime,
    pub(crate) exit_watch_task: JoinHandle<()>,
    pub(crate) stdout_task: JoinHandle<Result<()>>,
    pub(crate) stderr_task: JoinHandle<Result<()>>,
}

pub(crate) async fn spawn_plan_child(
    plan: &LaunchPlan,
    env: &BTreeMap<String, String>,
    sink: &TraceSink,
) -> Result<SpawnedChild> {
    let mut command = Command::new(&plan.command);
    command
        .args(&plan.args)
        .current_dir(&plan.cwd)
        .envs(env)
        .stdin(Stdio::null())
        .stdout(Stdio::piped())
        .stderr(Stdio::piped());

    let started = std::time::SystemTime::now();
    let (mut child, process_tree) = ProcessTree::spawn(&mut command)
        .with_context(|| format!("failed to spawn {}", plan.command))?;
    let process_group_id = child.id();
    sink.write(
        "process",
        "process.started",
        json!({ "pid": process_group_id }),
    )?;

    let stdout = child
        .stdout
        .take()
        .context("child stdout was not captured")?;
    let stderr = child
        .stderr
        .take()
        .context("child stderr was not captured")?;
    let stdout_task = tokio::spawn(pipe_output(stdout, false, sink.clone()));
    let stderr_task = tokio::spawn(pipe_output(stderr, true, sink.clone()));

    let child = Arc::new(Mutex::new(child));
    let exit_watch_task = tokio::spawn(watch_for_unexpected_exit(
        child.clone(),
        sink.clone(),
        plan.instance_dir.clone(),
        plan.cwd.clone(),
        started,
    ));

    Ok(SpawnedChild {
        child,
        process_group_id,
        process_tree,
        started,
        exit_watch_task,
        stdout_task,
        stderr_task,
    })
}

pub(crate) async fn stop_instance_process(
    instance: &mut RunningInstance,
    grace: Duration,
) -> Result<Option<Termination>> {
    if let Some(task) = instance.exit_watch_task.take() {
        task.abort();
        let _ = task.await;
    }
    #[cfg(windows)]
    let shutdown_requested = if instance.child.is_some() {
        timeout(
            grace.min(Duration::from_secs(3)),
            instance
                .control
                .call(&instance.plan.instance_id, "lifecycle.shutdown", json!({})),
        )
        .await
        .is_ok_and(|result| result.is_ok())
    } else {
        false
    };
    instance.control.reset().await;
    let ended = match instance.child.take() {
        Some(child) => {
            let mut child = child.lock().await;
            #[cfg(unix)]
            let ended =
                terminate_instance_process(&mut child, instance.process_group_id.take(), grace)
                    .await?;
            #[cfg(windows)]
            let ended = terminate_windows_process(
                &mut child,
                instance.process_tree.as_ref(),
                grace,
                shutdown_requested,
            )
            .await?;
            Some(ended)
        }
        None => None,
    };
    // Closing the job also reaps any descendants that outlived the JVM.
    instance.process_tree.take();
    let mut failures = Vec::new();
    for task in [instance.stdout_task.take(), instance.stderr_task.take()]
        .into_iter()
        .flatten()
    {
        if let Err(error) = drain_output_task(task).await {
            failures.push(format!("{error:#}"));
        }
    }
    anyhow::ensure!(
        failures.is_empty(),
        "process output cleanup failed: {}",
        failures.join("; ")
    );
    Ok(ended)
}

async fn apply_auto_connect(
    role: InstanceRole,
    server_id: Option<&str>,
    game: &mut GameConfig,
    instances: &SharedInstances,
) -> Result<()> {
    if role != InstanceRole::Client {
        anyhow::ensure!(server_id.is_none(), "serverId is only valid for a client");
        return Ok(());
    }

    if let Some(id) = server_id {
        let plan = {
            let state = instances.lock().await;
            state
                .get(id)
                .with_context(|| format!("unknown serverId {id}"))?
                .plan
                .clone()
        };
        anyhow::ensure!(
            plan.role == InstanceRole::Server,
            "serverId {id} is not a server"
        );
        let target = &plan.resolved;
        anyhow::ensure!(
            target.loader == game.loader,
            "serverId {id} uses a different loader"
        );
        // Separate server and client profiles may be intentional. Compare their resolved
        // targets and pin any "latest" selectors before preparing the client.
        let resolved = blockwright::loader::resolve_versions(game).await?;
        anyhow::ensure!(
            target.minecraft_version == resolved.minecraft_version
                && target.loader_version == resolved.loader_version,
            "serverId {id} runs Minecraft {} / {} {}, client requested Minecraft {} / {} {}",
            target.minecraft_version,
            target.loader.id(),
            target.loader_version,
            resolved.minecraft_version,
            resolved.loader.id(),
            resolved.loader_version
        );
        game.minecraft_version = resolved.minecraft_version;
        game.loader_version = resolved.loader_version;
        game.client.connect_port_file = Some(
            plan.server_port_file
                .clone()
                .with_context(|| format!("serverId {id} has no port file"))?,
        );
    } else {
        // Standalone clients retain discovery and their configured endpoint fallback.
        let state = instances.lock().await;
        game.client.connect_port_file = state
            .values()
            .filter(|instance| {
                instance.plan.role == InstanceRole::Server
                    && instance.plan.resolved.loader == game.loader
                    && instance.plan.resolved.minecraft_version == game.minecraft_version
                    && (game.loader_version == "latest"
                        || instance.plan.resolved.loader_version == game.loader_version)
            })
            .find_map(|instance| instance.plan.server_port_file.clone());
    }
    Ok(())
}

fn register_instance(running: &RunningInstance) {
    let Some(pid) = running.process_group_id else {
        return;
    };
    let plan = &running.plan;
    let record = registry::InstanceRecord {
        instance_id: plan.instance_id.clone(),
        role: plan.role,
        pid,
        instance_dir: plan.instance_dir.clone(),
        trace_path: Some(plan.trace_path.clone()),
        config: Some(running.config_path.clone()),
        started_at: chrono::Utc::now().to_rfc3339(),
        process_identity: blockwright::process::identity(pid),
        platform: Some(blockwright::platform::TARGET.to_string()),
    };
    let root = match std::env::current_dir() {
        Ok(root) => root,
        Err(_) => return,
    };
    if let Err(error) = registry::write(&root, &record) {
        let _ = running.sink.write(
            "driver",
            "registry.write.error",
            json!({ "error": error.to_string() }),
        );
    }
}

pub(crate) async fn close_instance(
    params: InstanceCloseParams,
    instances: SharedInstances,
) -> Result<InstanceCloseResult> {
    let mut instance = {
        let mut instances = instances.lock().await;
        instances
            .remove(&params.instance_id)
            .with_context(|| format!("unknown instance: {}", params.instance_id))?
    };

    // Evidence failures cannot bypass the game's normal world-save path.
    let close_trace_error = instance
        .sink
        .write("driver", "lifecycle.close", json!({}))
        .err();

    let grace = params
        .grace_ms
        .map(Duration::from_millis)
        .unwrap_or(DEFAULT_CLOSE_GRACE);
    let stopped = stop_instance_process(&mut instance, grace).await;
    if stopped.is_ok() || instance.process_tree.is_none() {
        if let Ok(root) = std::env::current_dir() {
            registry::remove(&root, &params.instance_id);
        }
    }
    if let Some(task) = instance.control_task.take() {
        task.abort();
    }
    let ended = stopped?;

    let plan = &instance.plan;
    // A game can crash and hang instead of exiting; whatever it left behind is reported here too.
    let crash = crash_evidence(&plan.instance_dir, &plan.cwd, instance.started);
    let outcome = close_outcome(ended.as_ref(), crash.is_empty());
    let mut exit = serde_json::to_value(&outcome)?;
    exit.as_object_mut()
        .expect("an object")
        .extend(crash.clone());
    let exit_trace_error = instance.sink.write("process", "process.exit", exit).err();
    if let Some(error) = close_trace_error.or(exit_trace_error) {
        return Err(error).context("game stopped but lifecycle trace could not be saved");
    }

    let sink = &instance.sink;
    // A crash report or JVM crash log found now keeps the dir too, so the files it names still exist.
    let keep = instance.keep_instance_dir
        || params.keep_projection
        || !crash.is_empty()
        || !outcome.success;
    if !keep && !failed(&plan.instance_dir) {
        reclaim_dir(sink, &plan.instance_dir)?;
    }

    Ok(InstanceCloseResult {
        code: outcome.code,
        signal: outcome.signal,
        success: outcome.success,
        terminated: outcome.terminated,
        killed: outcome.killed,
        crash,
    })
}

/// How long a close allows normal game shutdown and world saving to finish.
/// The driver also bounds signal/EOF teardown with its separate total budget.
pub(crate) const DEFAULT_CLOSE_GRACE: Duration = Duration::from_secs(30);
/// How long a close waits for the process after SIGKILL.
const KILL_WAIT: Duration = Duration::from_secs(10);

/// How a process ended when the driver closed it.
#[derive(Debug)]
pub(crate) struct Termination {
    pub(crate) status: ExitStatus,
    /// The process was still running, so the driver signalled it; false when it had exited on its own.
    pub(crate) terminated: bool,
    /// It outlived SIGTERM's grace period (or had no process group to signal) and was SIGKILLed.
    pub(crate) killed: bool,
}

#[derive(Debug, serde::Serialize, PartialEq)]
pub(crate) struct CloseOutcome {
    pub(crate) code: Option<i32>,
    pub(crate) signal: Option<i32>,
    pub(crate) success: bool,
    pub(crate) terminated: bool,
    pub(crate) killed: bool,
}

/// A process that exited on its own succeeded when its status did. One the driver stopped succeeded
/// when it went on SIGTERM (exit 0, 128+SIGTERM as the JVM reports it, or the signal itself) and left
/// no crash evidence behind; one that had to be SIGKILLed did not.
pub(crate) fn close_outcome(ended: Option<&Termination>, no_crash: bool) -> CloseOutcome {
    let Some(ended) = ended else {
        return CloseOutcome {
            code: None,
            signal: None,
            success: true,
            terminated: false,
            killed: false,
        };
    };
    let code = ended.status.code();
    let signal = exit_signal(&ended.status);
    let success = if !ended.terminated {
        ended.status.success()
    } else {
        !ended.killed && no_crash && graceful_status(&ended.status)
    };
    CloseOutcome {
        code,
        signal,
        success,
        terminated: ended.terminated,
        killed: ended.killed,
    }
}

fn graceful_status(status: &ExitStatus) -> bool {
    #[cfg(unix)]
    {
        status.success()
            || status.code() == Some(128 + libc::SIGTERM)
            || exit_signal(status) == Some(libc::SIGTERM)
    }
    #[cfg(windows)]
    {
        status.success()
    }
}

/// Written into an instance dir when its game dies (the TypeScript side writes it for a failed
/// test); such a dir outlives the close so there is something to look at.
const FAILURE_MARKER: &str = ".blockwright-failed";

fn failed(instance_dir: &Path) -> bool {
    instance_dir.join(FAILURE_MARKER).exists()
        || std::fs::read_dir(instance_dir.join("crash-reports"))
            .is_ok_and(|mut entries| entries.next().is_some())
}

fn reclaim_dir(sink: &TraceSink, path: &Path) -> Result<()> {
    if !path.is_dir() {
        return Ok(());
    }
    match blockwright::platform::remove_owned_dir_all(path) {
        Ok(()) => sink.write("driver", "lifecycle.reclaim", json!({ "path": path })),
        Err(error) => {
            sink.write(
                "driver",
                "lifecycle.reclaim.error",
                json!({ "path": path, "error": error.to_string() }),
            )?;
            Err(error).with_context(|| format!("failed to reclaim {}", path.display()))
        }
    }
}

pub(crate) async fn shutdown_all(instances: SharedInstances) -> Result<()> {
    let ids = {
        let instances = instances.lock().await;
        instances.keys().cloned().collect::<Vec<_>>()
    };

    let mut closing = tokio::task::JoinSet::new();
    for instance_id in ids {
        closing.spawn(close_instance(
            InstanceCloseParams {
                instance_id,
                keep_projection: false,
                grace_ms: None,
            },
            instances.clone(),
        ));
    }
    let mut failures = Vec::new();
    while let Some(result) = closing.join_next().await {
        match result {
            Ok(Ok(result)) if result.success => {}
            Ok(Ok(result)) => failures.push(format!(
                "instance cleanup was unsuccessful: code={:?}, killed={}",
                result.code, result.killed
            )),
            Ok(Err(error)) => failures.push(format!("{error:#}")),
            Err(error) => failures.push(error.to_string()),
        }
    }
    anyhow::ensure!(
        failures.is_empty(),
        "instance cleanup failed: {}",
        failures.join("; ")
    );
    Ok(())
}

async fn watch_for_unexpected_exit(
    child: Arc<Mutex<Child>>,
    sink: TraceSink,
    instance_dir: PathBuf,
    cwd: PathBuf,
    started: std::time::SystemTime,
) {
    loop {
        sleep(Duration::from_millis(200)).await;
        let status = {
            let mut child = child.lock().await;
            match child.try_wait() {
                Ok(Some(status)) => status,
                Ok(None) => continue,

                Err(_) => return,
            }
        };
        if !status.success() {
            let _ = std::fs::write(instance_dir.join(FAILURE_MARKER), b"failed\n");
        }
        let mut data = json!({
            "code": status.code(),
            "signal": exit_signal(&status),
            "success": status.success(),
        });
        if !status.success() {
            let crash = crash_evidence(&instance_dir, &cwd, started);
            data.as_object_mut().expect("an object").extend(crash);
        }
        let _ = sink.write("process", "process.died", data);
        return;
    }
}

/// The crash report and JVM fatal-error log a game left behind since it started, with the lines
/// that say what went wrong, so a caller learns the cause without opening the files:
/// `crashReport`, `crashSummary`, `jvmCrashLog`, `jvmCrashSummary`, each present only when found.
fn crash_evidence(
    instance_dir: &Path,
    cwd: &Path,
    since: std::time::SystemTime,
) -> serde_json::Map<String, serde_json::Value> {
    let mut data = serde_json::Map::new();
    if let Some(report) = newest_file(&instance_dir.join("crash-reports"), since, |_| true) {
        data.insert("crashReport".into(), json!(report));
        data.insert("crashSummary".into(), json!(crash_report_summary(&report)));
    }
    let hs_err = newest_file(cwd, since, |name| name.starts_with("hs_err_pid"))
        .or_else(|| newest_file(instance_dir, since, |name| name.starts_with("hs_err_pid")));
    if let Some(log) = hs_err {
        data.insert("jvmCrashLog".into(), json!(log));
        data.insert("jvmCrashSummary".into(), json!(jvm_crash_summary(&log)));
    }
    data
}

fn newest_file(
    dir: &Path,
    since: std::time::SystemTime,
    accept: impl Fn(&str) -> bool,
) -> Option<PathBuf> {
    std::fs::read_dir(dir)
        .ok()?
        .flatten()
        .filter(|entry| entry.file_name().to_str().is_some_and(&accept))
        .filter_map(|entry| Some((entry.metadata().ok()?.modified().ok()?, entry.path())))
        .filter(|(modified, _)| *modified >= since)
        .max_by_key(|(modified, _)| *modified)
        .map(|(_, path)| path)
}

/// `Description:` and the exception with its first frames from a Minecraft crash report.
fn crash_report_summary(path: &Path) -> Vec<String> {
    let Ok(text) = std::fs::read_to_string(path) else {
        return Vec::new();
    };
    let mut lines = text
        .lines()
        .skip_while(|line| !line.starts_with("Description:"));
    let mut summary: Vec<String> = lines.next().map(str::to_string).into_iter().collect();
    summary.extend(
        lines
            .skip_while(|line| line.trim().is_empty())
            .take_while(|line| !line.trim().is_empty())
            .take(5)
            .map(|line| line.trim_end().to_string()),
    );
    summary
}

/// The header lines of a HotSpot `hs_err_pid*.log`: the signal and the problematic frame.
fn jvm_crash_summary(path: &Path) -> Vec<String> {
    let Ok(text) = std::fs::read_to_string(path) else {
        return Vec::new();
    };
    text.lines()
        .take_while(|line| line.starts_with('#') || line.trim().is_empty())
        .map(|line| line.trim_start_matches('#').trim())
        .filter(|line| {
            !line.is_empty() && !line.starts_with("If you would like") && !line.starts_with("http")
        })
        .take(8)
        .map(str::to_string)
        .collect()
}

fn exit_signal(status: &ExitStatus) -> Option<i32> {
    #[cfg(unix)]
    {
        use std::os::unix::process::ExitStatusExt;
        status.signal()
    }
    #[cfg(windows)]
    {
        let _ = status;
        None
    }
}

/// Stops the game: a process that already exited keeps its own status; otherwise its process group
/// gets SIGTERM and `grace` to exit (shutdown hooks run), then SIGKILL. Without a process group the
/// child alone is SIGKILLed at once.
#[cfg(unix)]
pub(crate) async fn terminate_instance_process(
    child: &mut Child,
    process_group_id: Option<u32>,
    grace: Duration,
) -> Result<Termination> {
    if let Some(status) = child
        .try_wait()
        .context("failed to poll the child process")?
    {
        return Ok(Termination {
            status,
            terminated: false,
            killed: false,
        });
    }
    if process_group_id.is_some() {
        signal_process_group(process_group_id, libc::SIGTERM);
        if let Ok(status) = timeout(grace, child.wait()).await {
            return Ok(Termination {
                status: status.context("failed to wait for child process")?,
                terminated: true,
                killed: false,
            });
        }
        signal_process_group(process_group_id, libc::SIGKILL);
    }
    let _ = child.start_kill();
    let status = timeout(KILL_WAIT, child.wait())
        .await
        .context("timed out waiting for child process after SIGKILL")?
        .context("failed to wait for child process after SIGKILL")?;
    Ok(Termination {
        status,
        terminated: true,
        killed: true,
    })
}

#[cfg(unix)]
fn signal_process_group(process_group_id: Option<u32>, signal: i32) {
    if let Some(pid) = process_group_id {
        blockwright::process::signal(pid, signal);
    }
}

#[cfg(windows)]
async fn terminate_windows_process(
    child: &mut Child,
    tree: Option<&ProcessTree>,
    grace: Duration,
    shutdown_requested: bool,
) -> Result<Termination> {
    if let Some(status) = child.try_wait().context("failed to poll child process")? {
        return Ok(Termination {
            status,
            terminated: shutdown_requested,
            killed: false,
        });
    }
    if shutdown_requested {
        if let Ok(status) = timeout(grace, child.wait()).await {
            return Ok(Termination {
                status: status.context("failed waiting for normal process exit")?,
                terminated: true,
                killed: false,
            });
        }
    }
    if let Some(tree) = tree {
        tree.kill()?;
    }
    let _ = child.start_kill();
    let status = timeout(KILL_WAIT, child.wait())
        .await
        .context("timed out waiting for forced process exit")??;
    Ok(Termination {
        status,
        terminated: true,
        killed: true,
    })
}

pub(crate) async fn drain_output_task(mut task: JoinHandle<Result<()>>) -> Result<()> {
    match timeout(Duration::from_secs(5), &mut task).await {
        Ok(result) => result.context("process output task failed")?,
        Err(_) => {
            task.abort();
            let _ = task.await;
            anyhow::bail!("timed out draining process output");
        }
    }
}

pub(crate) async fn pipe_output<R>(reader: R, stderr: bool, sink: TraceSink) -> Result<()>
where
    R: AsyncRead + Unpin,
{
    let mut reader = BufReader::new(reader);
    let mut bytes = Vec::new();
    while reader.read_until(b'\n', &mut bytes).await? != 0 {
        if bytes.last() == Some(&b'\n') {
            bytes.pop();
        }
        if bytes.last() == Some(&b'\r') {
            bytes.pop();
        }
        let line = String::from_utf8_lossy(&bytes);
        let lossy = matches!(line, std::borrow::Cow::Owned(_));
        sink.write(
            "process",
            if stderr {
                "process.stderr"
            } else {
                "process.stdout"
            },
            json!({ "line": line, "lossyUtf8": lossy }),
        )?;
        bytes.clear();
    }

    Ok(())
}

#[cfg(test)]
pub(crate) fn test_instance(role: InstanceRole) -> RunningInstance {
    let mut plan = test_plan(
        "test",
        PathBuf::from("/nonexistent/blockwright-test-instance"),
        Vec::new(),
    );
    plan.role = role;
    plan.server_port_file = None;
    test_instance_with(plan)
}

#[cfg(test)]
pub(crate) fn test_instance_with(plan: LaunchPlan) -> RunningInstance {
    let sink = TraceSink::create(if cfg!(windows) { "NUL" } else { "/dev/null" }, "test").unwrap();
    let control = AgentControlHandle::over(super::control::ControlMux::closed(
        "this test instance has no agent",
    ));
    RunningInstance {
        instance_lock: None,
        plan: Arc::new(plan),
        sink,
        child: None,
        process_group_id: None,
        process_tree: None,
        exit_watch_task: None,
        control,
        control_task: None,
        stdout_task: None,
        stderr_task: None,
        config_path: PathBuf::from("blockwright.toml"),
        keep_instance_dir: false,
        started: std::time::SystemTime::now(),
    }
}

#[cfg(test)]
pub(crate) fn test_plan(instance_id: &str, instance_dir: PathBuf, args: Vec<String>) -> LaunchPlan {
    use blockwright::loader::{ResolvedVersions, RuntimeRequirements};
    LaunchPlan {
        instance_id: instance_id.to_string(),
        role: InstanceRole::Server,
        trace_path: instance_dir.join("trace.ndjson"),
        command: "/bin/sh".to_string(),
        args,
        cwd: instance_dir.clone(),
        instance_dir,
        env: BTreeMap::new(),
        mods: Vec::new(),
        resolved: ResolvedVersions {
            loader: blockwright::config::Loader::NeoForge,
            minecraft_version: "1.21.1".to_string(),
            loader_version: "21.1.0".to_string(),
        },
        requirements: RuntimeRequirements {
            java_runtime: "java".to_string(),
            minimum_java: 21,
            managed_agent_minecraft: "1.21.1".to_string(),
            managed_agent_loader: "21.1.0".to_string(),
            managed_agent_java_release: 21,
        },
        warnings: Vec::new(),
        server_port_file: Some(PathBuf::from("/nonexistent/blockwright-server-port")),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[tokio::test]
    async fn failed_spawn_releases_its_control_listener() {
        let root = std::env::temp_dir().join(format!("bw-failed-spawn-{}", std::process::id()));
        std::fs::create_dir_all(&root).unwrap();
        let listener = TcpListener::bind("127.0.0.1:0").await.unwrap();
        let address = listener.local_addr().unwrap();
        let mut plan = test_plan("failed-spawn", root.clone(), vec![]);
        plan.command = root
            .join("nonexistent-executable")
            .to_string_lossy()
            .into_owned();
        assert!(
            spawn_plan(Arc::new(plan), listener, root.join("config.toml"))
                .await
                .is_err()
        );
        // Tests running in parallel fork children that hold a copy of this socket until
        // they exec, so only a listener that stays bound counts as a leak.
        let deadline = tokio::time::Instant::now() + Duration::from_secs(5);
        let rebound = loop {
            match TcpListener::bind(address).await {
                Ok(listener) => break listener,
                Err(error) => assert!(
                    error.kind() == std::io::ErrorKind::AddrInUse
                        && tokio::time::Instant::now() < deadline,
                    "failed launch leaked its listener: {error}"
                ),
            }
            tokio::time::sleep(Duration::from_millis(10)).await;
        };
        drop(rebound);
        blockwright::platform::remove_owned_dir_all(&root).unwrap();
    }

    #[tokio::test]
    async fn dropping_an_unregistered_instance_aborts_its_background_tasks() {
        let mut instance = test_instance(InstanceRole::Server);
        let control = tokio::spawn(std::future::pending::<()>());
        let watcher = tokio::spawn(std::future::pending::<()>());
        let stdout = tokio::spawn(std::future::pending::<Result<()>>());
        let handles = [
            control.abort_handle(),
            watcher.abort_handle(),
            stdout.abort_handle(),
        ];
        instance.control_task = Some(control);
        instance.exit_watch_task = Some(watcher);
        instance.stdout_task = Some(stdout);
        drop(instance);
        timeout(Duration::from_secs(2), async {
            while handles.iter().any(|handle| !handle.is_finished()) {
                tokio::task::yield_now().await;
            }
        })
        .await
        .expect("instance drop detached an owned task");
    }

    #[tokio::test]
    async fn close_reports_a_failed_output_task() {
        let instances: SharedInstances = Default::default();
        let mut instance = test_instance(InstanceRole::Server);
        instance.stdout_task = Some(tokio::spawn(async { anyhow::bail!("output read failed") }));
        instances.lock().await.insert("test".into(), instance);
        let error = close_instance(
            InstanceCloseParams {
                instance_id: "test".into(),
                keep_projection: true,
                grace_ms: None,
            },
            instances,
        )
        .await
        .unwrap_err();
        assert!(format!("{error:#}").contains("output read failed"));
    }

    #[tokio::test]
    async fn non_utf8_output_does_not_discard_subsequent_lines() {
        use tokio::io::AsyncWriteExt;
        let root = std::env::temp_dir().join(format!("bw-output-encoding-{}", std::process::id()));
        let path = root.join("trace.ndjson");
        let sink = TraceSink::create(&path, "output").unwrap();
        let (mut write, read) = tokio::io::duplex(256);
        write.write_all(b"\xff\xfe\r\nnext-line\n").await.unwrap();
        drop(write);
        pipe_output(read, false, sink.clone()).await.unwrap();
        let events: Vec<serde_json::Value> = std::fs::read_to_string(&path)
            .unwrap()
            .lines()
            .map(|line| serde_json::from_str(line).unwrap())
            .collect();
        assert_eq!(events.len(), 2);
        assert_eq!(events[0]["data"]["lossyUtf8"], true);
        assert_eq!(events[1]["data"]["line"], "next-line");
        drop(sink);
        blockwright::platform::remove_owned_dir_all(&root).unwrap();
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn a_trace_write_failure_still_allows_normal_game_shutdown() {
        let (child, pgid) = spawn_group("trap 'exit 143' TERM; while :; do sleep 0.05; done");
        sleep(Duration::from_millis(100)).await;
        let mut instance = test_instance(InstanceRole::Server);
        instance.sink = TraceSink::create("/dev/full", "trace-failure").unwrap();
        instance.child = Some(Arc::new(Mutex::new(child)));
        instance.process_group_id = pgid;
        let owner = instance.child.clone().unwrap();
        let instances: SharedInstances = Default::default();
        instances.lock().await.insert("test".into(), instance);
        let error = close_instance(
            InstanceCloseParams {
                instance_id: "test".into(),
                keep_projection: true,
                grace_ms: Some(5_000),
            },
            instances,
        )
        .await
        .unwrap_err();
        assert!(format!("{error:#}").contains("lifecycle trace"));
        assert_eq!(
            owner.lock().await.try_wait().unwrap().unwrap().code(),
            Some(143)
        );
    }

    #[test]
    fn a_dead_game_names_its_crash_report_and_jvm_log_with_their_key_lines() {
        let root = std::env::temp_dir().join(format!("bw-crash-evidence-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        std::fs::create_dir_all(root.join("crash-reports")).unwrap();
        let since = std::time::SystemTime::now() - Duration::from_secs(1);
        std::fs::write(
            root.join("crash-reports").join("crash-client.txt"),
            "---- Minecraft Crash Report ----\n// Oops.\n\nTime: now\nDescription: Rendering screen\n\n\
             java.lang.IllegalStateException: Image is not allocated.\n\tat a.b.C.d(C.java:1)\n\n-- Head --\n",
        )
        .unwrap();
        std::fs::write(
            root.join("hs_err_pid42.log"),
            "#\n# A fatal error has been detected by the Java Runtime Environment:\n#\n#  SIGSEGV (0xb) at pc=0x1\n#\n\
             # If you would like to submit a bug report\n#\n\n---------------  S U M M A R Y ------------\n",
        )
        .unwrap();

        let data = serde_json::Value::Object(crash_evidence(&root, &root, since));

        assert_eq!(
            data["crashSummary"],
            json!([
                "Description: Rendering screen",
                "java.lang.IllegalStateException: Image is not allocated.",
                "\tat a.b.C.d(C.java:1)"
            ])
        );
        assert!(data["crashReport"]
            .as_str()
            .unwrap()
            .ends_with("crash-client.txt"));
        assert_eq!(
            data["jvmCrashSummary"],
            json!([
                "A fatal error has been detected by the Java Runtime Environment:",
                "SIGSEGV (0xb) at pc=0x1"
            ])
        );
        let _ = std::fs::remove_dir_all(&root);
    }

    #[tokio::test]
    async fn auto_connect_points_client_at_running_server_port_file() {
        let instances: SharedInstances = Default::default();
        {
            let mut guard = instances.lock().await;
            let mut plan = test_plan("server", PathBuf::from("/nonexistent"), Vec::new());
            plan.server_port_file = Some(PathBuf::from("/srv/one/blockwright-server-port"));
            guard.insert("server".to_string(), test_instance_with(plan));
        }

        let mut game = GameConfig::default();
        apply_auto_connect(InstanceRole::Client, None, &mut game, &instances)
            .await
            .unwrap();
        assert_eq!(
            game.client.connect_port_file.as_deref(),
            Some(Path::new("/srv/one/blockwright-server-port"))
        );
        game.minecraft_version = "26.1.2".into();
        apply_auto_connect(InstanceRole::Client, None, &mut game, &instances)
            .await
            .unwrap();
        assert!(game.client.connect_port_file.is_none());
        game.minecraft_version = "1.21.1".into();
        game.loader_version = "21.1.3".into();
        apply_auto_connect(InstanceRole::Client, None, &mut game, &instances)
            .await
            .unwrap();
        assert!(game.client.connect_port_file.is_none());
        let mut forge = GameConfig {
            loader: blockwright::config::Loader::Forge,
            ..Default::default()
        };
        apply_auto_connect(InstanceRole::Client, None, &mut forge, &instances)
            .await
            .unwrap();
        assert_eq!(forge.client.connect_port_file, None);
        let mut server = GameConfig::default();
        apply_auto_connect(InstanceRole::Server, None, &mut server, &instances)
            .await
            .unwrap();
        assert_eq!(server.client.connect_port_file, None);
    }

    #[tokio::test]
    async fn explicit_pair_uses_only_the_selected_server_and_checks_its_target() {
        let instances: SharedInstances = Default::default();
        {
            let mut guard = instances.lock().await;
            for id in ["first", "second"] {
                let mut plan = test_plan(id, PathBuf::from("/nonexistent"), Vec::new());
                plan.server_port_file = Some(PathBuf::from(id));
                guard.insert(id.to_string(), test_instance_with(plan));
            }
            guard.insert("client".to_string(), test_instance(InstanceRole::Client));
        }
        let mut game = GameConfig {
            loader_version: "21.1.0".into(),
            ..Default::default()
        };
        for id in ["second", "first"] {
            apply_auto_connect(InstanceRole::Client, Some(id), &mut game, &instances)
                .await
                .unwrap();
            assert_eq!(
                game.client.connect_port_file.as_deref(),
                Some(Path::new(id))
            );
        }
        for id in ["missing", "client"] {
            assert!(
                apply_auto_connect(InstanceRole::Client, Some(id), &mut game, &instances)
                    .await
                    .is_err()
            );
        }
        assert!(
            apply_auto_connect(InstanceRole::Server, Some("first"), &mut game, &instances)
                .await
                .is_err()
        );
        game.minecraft_version = "1.21.2".into();
        assert!(
            apply_auto_connect(InstanceRole::Client, Some("first"), &mut game, &instances)
                .await
                .is_err()
        );
        game.minecraft_version = "1.21.1".into();
        game.loader_version = "21.1.1".into();
        assert!(
            apply_auto_connect(InstanceRole::Client, Some("first"), &mut game, &instances)
                .await
                .is_err()
        );
        game.loader = blockwright::config::Loader::Forge;
        assert!(
            apply_auto_connect(InstanceRole::Client, Some("first"), &mut game, &instances)
                .await
                .is_err()
        );
    }

    #[tokio::test]
    async fn shutdown_runs_twice_without_complaining_so_a_signal_can_race_a_stdin_close() {
        let instances: SharedInstances = Default::default();
        {
            let mut guard = instances.lock().await;
            guard.insert("server".to_string(), test_instance(InstanceRole::Server));
            guard.insert("client".to_string(), test_instance(InstanceRole::Client));
        }

        shutdown_all(instances.clone()).await.unwrap();
        shutdown_all(instances.clone()).await.unwrap();

        assert!(instances.lock().await.is_empty());
    }

    #[tokio::test]
    async fn closing_keeps_the_instance_dir_only_when_it_failed() {
        let root = std::env::temp_dir().join(format!("bw-close-keep-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        for (name, crashed) in [("failed-run", true), ("clean-run", false)] {
            let instance_dir = root.join(name);
            std::fs::create_dir_all(&instance_dir).unwrap();
            if crashed {
                std::fs::create_dir_all(instance_dir.join("crash-reports")).unwrap();
                std::fs::write(
                    instance_dir.join("crash-reports").join("crash.txt"),
                    b"boom",
                )
                .unwrap();
            }

            let instances: SharedInstances = Default::default();
            {
                let mut guard = instances.lock().await;
                let mut plan = test_plan(name, instance_dir.clone(), Vec::new());
                plan.server_port_file = None;
                guard.insert(name.to_string(), test_instance_with(plan));
            }

            shutdown_all(instances).await.unwrap();

            assert_eq!(instance_dir.exists(), crashed, "{name}");
        }
        let _ = std::fs::remove_dir_all(&root);
    }

    #[tokio::test]
    async fn closing_a_game_that_left_a_crash_report_returns_its_summary() {
        let root = std::env::temp_dir().join(format!("bw-close-crash-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        std::fs::create_dir_all(root.join("crash-reports")).unwrap();
        std::fs::write(
            root.join("crash-reports").join("crash-server.txt"),
            "Description: Ticking entity\n\njava.lang.NullPointerException: boom\n",
        )
        .unwrap();
        let instances: SharedInstances = Default::default();
        let mut instance = test_instance_with(test_plan("hung", root.clone(), Vec::new()));
        instance.started = std::time::SystemTime::now() - Duration::from_secs(5);
        instances.lock().await.insert("hung".to_string(), instance);

        let result = close_instance(
            InstanceCloseParams {
                instance_id: "hung".to_string(),
                keep_projection: false,
                grace_ms: None,
            },
            instances,
        )
        .await
        .unwrap();
        let result = serde_json::to_value(result).unwrap();

        assert_eq!(
            result["crashSummary"],
            json!([
                "Description: Ticking entity",
                "java.lang.NullPointerException: boom"
            ])
        );
        assert!(result["crashReport"]
            .as_str()
            .unwrap()
            .ends_with("crash-server.txt"));
        assert!(result.get("jvmCrashLog").is_none());
        let _ = std::fs::remove_dir_all(&root);
    }

    #[cfg(unix)]
    fn spawn_group(script: &str) -> (Child, Option<u32>) {
        let mut command = Command::new("/bin/sh");
        command.args(["-c", script]).process_group(0);
        let child = command.spawn().unwrap();
        let pid = child.id();
        (child, pid)
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn a_process_that_already_exited_keeps_its_own_status() {
        let (mut child, pgid) = spawn_group("exit 3");
        sleep(Duration::from_millis(300)).await;

        let ended = terminate_instance_process(&mut child, pgid, Duration::from_secs(5))
            .await
            .unwrap();

        assert!(!ended.terminated && !ended.killed);
        assert_eq!(ended.status.code(), Some(3));
        let outcome = close_outcome(Some(&ended), true);
        assert_eq!(
            outcome,
            CloseOutcome {
                code: Some(3),
                signal: None,
                success: false,
                terminated: false,
                killed: false
            }
        );
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn sigterm_comes_first_and_a_process_that_heeds_it_is_a_clean_stop() {
        // Exits the way a JVM does on SIGTERM: shutdown hooks run, then status 128+15.
        let (mut child, pgid) =
            spawn_group("trap 'sleep 0.2; exit 143' TERM; while :; do sleep 0.05; done");
        sleep(Duration::from_millis(200)).await;
        let started = std::time::Instant::now();

        let ended = terminate_instance_process(&mut child, pgid, Duration::from_secs(5))
            .await
            .unwrap();

        assert!(
            started.elapsed() < Duration::from_secs(3),
            "{:?}",
            started.elapsed()
        );
        assert!(ended.terminated && !ended.killed);
        assert_eq!(
            close_outcome(Some(&ended), true),
            CloseOutcome {
                code: Some(143),
                signal: None,
                success: true,
                terminated: true,
                killed: false
            }
        );
        assert!(
            !close_outcome(Some(&ended), false).success,
            "a stop that left crash evidence is no success"
        );
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn a_process_killed_by_the_sigterm_itself_reports_the_signal() {
        let (mut child, pgid) = spawn_group("exec sleep 30");
        sleep(Duration::from_millis(100)).await;

        let ended = terminate_instance_process(&mut child, pgid, Duration::from_secs(5))
            .await
            .unwrap();

        let outcome = close_outcome(Some(&ended), true);
        assert_eq!(outcome.signal, Some(libc::SIGTERM));
        assert_eq!(outcome.code, None);
        assert!(outcome.success && outcome.terminated && !outcome.killed);
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn a_process_that_ignores_sigterm_is_killed_after_the_grace_period() {
        let (mut child, pgid) = spawn_group("trap '' TERM; while :; do sleep 0.05; done");
        sleep(Duration::from_millis(100)).await;
        let started = std::time::Instant::now();

        let ended = terminate_instance_process(&mut child, pgid, Duration::from_millis(400))
            .await
            .unwrap();

        let waited = started.elapsed();
        assert!(waited >= Duration::from_millis(400), "{waited:?}");
        assert!(waited < Duration::from_secs(5), "{waited:?}");
        let outcome = close_outcome(Some(&ended), true);
        assert_eq!(outcome.signal, Some(libc::SIGKILL));
        assert!(outcome.terminated && outcome.killed && !outcome.success);
    }

    #[cfg(unix)]
    #[tokio::test]
    async fn without_a_process_group_the_child_is_killed_at_once() {
        let (mut child, _) = spawn_group("trap '' TERM; while :; do sleep 0.05; done");
        let ended = terminate_instance_process(&mut child, None, Duration::from_secs(30))
            .await
            .unwrap();
        assert!(ended.killed);
        assert_eq!(exit_signal(&ended.status), Some(libc::SIGKILL));
    }

    #[cfg(windows)]
    #[test]
    #[ignore = "auxiliary process, invoked by termination tests"]
    fn process_helper() {
        let delay: u64 = std::env::var("BLOCKWRIGHT_TEST_EXIT_DELAY")
            .unwrap()
            .parse()
            .unwrap();
        std::thread::sleep(Duration::from_millis(delay));
    }

    #[cfg(windows)]
    fn spawn_windows_helper(delay_ms: u64) -> (Child, ProcessTree) {
        let mut command = Command::new(std::env::current_exe().unwrap());
        command
            .args([
                "--exact",
                "driver::launch::tests::process_helper",
                "--ignored",
            ])
            .env("BLOCKWRIGHT_TEST_EXIT_DELAY", delay_ms.to_string())
            .stdin(Stdio::null())
            .stdout(Stdio::null())
            .stderr(Stdio::null());
        ProcessTree::spawn(&mut command).unwrap()
    }

    #[cfg(windows)]
    #[tokio::test]
    async fn windows_normal_exit_is_awaited_without_forcing() {
        let (mut child, tree) = spawn_windows_helper(150);
        let ended =
            terminate_windows_process(&mut child, Some(&tree), Duration::from_secs(5), true)
                .await
                .unwrap();
        assert!(ended.terminated && !ended.killed);
        assert!(close_outcome(Some(&ended), true).success);
        assert_eq!(close_outcome(Some(&ended), true).signal, None);
    }

    #[cfg(windows)]
    #[tokio::test]
    async fn windows_unresponsive_game_is_forced_and_never_reports_success() {
        let (mut child, tree) = spawn_windows_helper(60_000);
        let before = std::time::Instant::now();
        let ended =
            terminate_windows_process(&mut child, Some(&tree), Duration::from_millis(50), true)
                .await
                .unwrap();
        assert!(before.elapsed() >= Duration::from_millis(50));
        let outcome = close_outcome(Some(&ended), true);
        assert!(outcome.terminated && outcome.killed && !outcome.success);
        assert_eq!(outcome.signal, None);
    }

    #[test]
    fn closing_an_instance_without_a_process_is_a_success() {
        assert_eq!(
            close_outcome(None, true),
            CloseOutcome {
                code: None,
                signal: None,
                success: true,
                terminated: false,
                killed: false
            }
        );
    }

    #[tokio::test]
    async fn auto_connect_keeps_configured_endpoint_without_server() {
        let instances: SharedInstances = Default::default();
        let mut game = GameConfig::default();
        game.client.connect = Some("10.0.0.5:25565".to_string());
        apply_auto_connect(InstanceRole::Client, None, &mut game, &instances)
            .await
            .unwrap();
        assert_eq!(game.client.connect.as_deref(), Some("10.0.0.5:25565"));
        assert_eq!(game.client.connect_port_file, None);
    }
}
