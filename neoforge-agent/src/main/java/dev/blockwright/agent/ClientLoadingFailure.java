package dev.blockwright.agent;

import net.neoforged.fml.ModLoadingIssue;

import java.io.File;
import java.util.List;

public final class ClientLoadingFailure {
    private ClientLoadingFailure() {
    }

    public static void exitOnModLoadingErrors(List<ModLoadingIssue> issues, File dumpedLocation) {
        if (!AgentTrace.isEnabled()) {
            return;
        }
        List<LoadingFailureReport.Issue> errors = issues.stream()
            .filter(issue -> issue.severity() == ModLoadingIssue.Severity.ERROR)
            .map(issue -> new LoadingFailureReport.Issue(
                issue.affectedMod() == null ? "?" : issue.affectedMod().getModId(),
                issue.translationKey(), issue.cause()))
            .toList();
        LoadingFailureReport.exit(errors, dumpedLocation, "net.neoforged.fml.ModLoadingException", ClientOffscreen::release);
    }
}
