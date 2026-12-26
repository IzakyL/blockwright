package dev.blockwright.agent;

import net.minecraftforge.fml.LoadingFailedException;
import net.minecraftforge.fml.ModLoadingException;

import java.io.File;
import java.util.List;

public final class ClientLoadingFailure {
    private ClientLoadingFailure() {
    }

    public static void exitOnModLoadingErrors(LoadingFailedException failure, File dumpedLocation) {
        // Forge also opens this screen for warnings, with no exception.
        if (failure == null || !AgentTrace.isEnabled()) {
            return;
        }
        List<LoadingFailureReport.Issue> errors = failure.getErrors().stream()
            .map(error -> new LoadingFailureReport.Issue(
                error.getModInfo() == null ? "?" : error.getModInfo().getModId(),
                error.getI18NMessage(), error.getCause()))
            .toList();
        LoadingFailureReport.exit(errors, dumpedLocation, ModLoadingException.class.getName(), ClientOffscreen::release);
    }
}
