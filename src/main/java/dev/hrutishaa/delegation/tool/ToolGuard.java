package dev.hrutishaa.delegation.tool;

import dev.hrutishaa.delegation.playbook.Playbook;
import org.springframework.stereotype.Component;

/**
 * The allowlist is mandatory. A playbook step, a selector, or a caller can name a tool,
 * but nothing is invoked until this guard accepts it.
 */
@Component
public final class ToolGuard {

    private final ToolRegistry registry;

    public ToolGuard(ToolRegistry registry) {
        this.registry = registry;
    }

    public void check(Playbook playbook, String toolName) {
        if (toolName == null || toolName.isBlank()) {
            throw new ToolNotAllowedException(
                    ToolNotAllowedException.Reason.BLANK,
                    toolName,
                    "Tool name is blank");
        }
        if (!playbook.allows(toolName)) {
            throw new ToolNotAllowedException(
                    ToolNotAllowedException.Reason.NOT_ON_ALLOWLIST,
                    toolName,
                    "Tool '" + toolName + "' is not on the allowlist for playbook '" + playbook.id() + "'");
        }
        if (!registry.registered(toolName)) {
            throw new ToolNotAllowedException(
                    ToolNotAllowedException.Reason.NOT_REGISTERED,
                    toolName,
                    "Tool '" + toolName + "' is not registered");
        }
    }
}
