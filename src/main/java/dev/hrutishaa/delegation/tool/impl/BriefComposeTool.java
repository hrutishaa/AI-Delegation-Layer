package dev.hrutishaa.delegation.tool.impl;

import dev.hrutishaa.delegation.tool.Args;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class BriefComposeTool implements Tool {

    @Override
    public String name() {
        return "brief.compose";
    }

    @Override
    public String description() {
        return "Compose a short brief from citations.";
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        String question = Args.text(arguments, "question");
        List<String> citations = Args.stringList(arguments, "citations");
        if (citations.isEmpty()) {
            return ToolResult.fail("No citations to compose from");
        }
        StringBuilder brief = new StringBuilder();
        brief.append("Question: ").append(question.strip()).append("\n\nFindings:\n");
        for (String citation : citations) {
            brief.append("- ").append(citation).append('\n');
        }
        brief.append("\nThis brief uses only the passages cited above.");
        return ToolResult.ok(
                Map.of("brief", brief.toString(), "citationCount", citations.size()),
                List.of("brief.composed"),
                "Composed a brief with " + citations.size() + " citation(s).");
    }
}
