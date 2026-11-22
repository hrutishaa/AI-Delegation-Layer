package dev.hrutishaa.delegation.error;

public final class RunNotFoundException extends RuntimeException {

    public RunNotFoundException(String runId) {
        super("No run with id '" + runId + "'");
    }
}
