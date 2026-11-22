package dev.hrutishaa.delegation.tool;

public final class ToolNotAllowedException extends RuntimeException {

    public enum Reason {
        BLANK,
        NOT_ON_ALLOWLIST,
        NOT_REGISTERED
    }

    private final Reason reason;
    private final String toolName;

    public ToolNotAllowedException(Reason reason, String toolName, String message) {
        super(message);
        this.reason = reason;
        this.toolName = toolName == null ? "" : toolName;
    }

    public Reason reason() {
        return reason;
    }

    public String toolName() {
        return toolName;
    }
}
