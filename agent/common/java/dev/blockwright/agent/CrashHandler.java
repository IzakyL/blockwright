package dev.blockwright.agent;

import com.google.gson.JsonArray;
import java.util.Objects;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.concurrent.atomic.AtomicBoolean;

public final class CrashHandler {
    private static final AtomicBoolean INSTALLED = new AtomicBoolean(false);

    private CrashHandler() {
    }

    static void install(String entrypointRole) {
        if (!AgentTrace.isEnabled()) {
            return;
        }
        if (!INSTALLED.compareAndSet(false, true)) {
            return;
        }
        String role = AgentTrace.configuredRole(entrypointRole);
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            emitCrash(role, thread.getName(), throwable);
        });
    }

    static void emitCrash(String role, String threadName, Throwable throwable) {
        try {
            StringWriter sw = new StringWriter();
            throwable.printStackTrace(new PrintWriter(sw));
            String stackTrace = sw.toString();

            JsonArray causeChain = buildCauseChain(throwable);

            AgentTrace.emit(
                "blockwright.crash",
                role,
                Json.of(
                    "thread", Objects.toString(threadName, ""),
                    "exceptionClass", throwable.getClass().getName(),
                    "message", Objects.toString(throwable.getMessage(), ""),
                    "causeChain", causeChain,
                    "stackTrace", stackTrace));
        } catch (Throwable ignored) {
        }
    }

    static JsonArray buildCauseChain(Throwable throwable) {
        JsonArray chain = new JsonArray();
        for (Throwable current = throwable; current != null && chain.size() < 16; current = current.getCause()) {
            chain.add(Json.of("class", current.getClass().getName(), "message", Objects.toString(current.getMessage(), "")));
        }
        return chain;
    }
}
