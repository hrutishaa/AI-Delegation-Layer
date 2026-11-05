package dev.hrutishaa.delegation.runtime;

public record StopDecision(RunStatus status, String reason) {

    public static StopDecision halt(String reason) {
        return new StopDecision(RunStatus.HALTED, reason);
    }

    public static StopDecision complete(String reason) {
        return new StopDecision(RunStatus.COMPLETED, reason);
    }
}
