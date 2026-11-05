package dev.hrutishaa.delegation.runtime;

import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.playbook.PlaybookStep;
import dev.hrutishaa.delegation.tool.Tokens;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolRegistry;
import org.springframework.stereotype.Component;

@Component
public final class PlaybookToolSelector implements ToolSelector {

    private final ToolRegistry registry;

    public PlaybookToolSelector(ToolRegistry registry) {
        this.registry = registry;
    }

    @Override
    public String select(Playbook playbook, PlaybookStep step, AgentState state) {
        if (!"auto".equals(step.tool())) {
            return step.tool();
        }
        if (playbook.toolsAllowed().isEmpty()) {
            return "";
        }
        String best = null;
        int bestScore = -1;
        for (String name : playbook.toolsAllowed()) {
            Tool tool = registry.find(name).orElse(null);
            if (tool == null) {
                continue;
            }
            int score = Tokens.overlap(step.instruction(), tool.name().replace('.', ' ') + " " + tool.description());
            if (score > bestScore) {
                bestScore = score;
                best = name;
            }
        }
        return best == null ? playbook.toolsAllowed().getFirst() : best;
    }
}
