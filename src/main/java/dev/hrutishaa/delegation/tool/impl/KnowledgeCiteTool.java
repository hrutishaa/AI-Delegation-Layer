package dev.hrutishaa.delegation.tool.impl;

import dev.hrutishaa.delegation.tool.Args;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolExecutionException;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class KnowledgeCiteTool implements Tool {

    @Override
    public String name() {
        return "knowledge.cite";
    }

    @Override
    public String description() {
        return "Format citations from passages that were already retrieved.";
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        List<Map<String, Object>> passages = Args.objectList(arguments, "passages");
        if (passages.isEmpty()) {
            return ToolResult.fail("No passages to cite");
        }
        List<String> citations = new ArrayList<>();
        for (Map<String, Object> passage : passages) {
            String source = text(passage, "source");
            String title = text(passage, "title");
            String body = text(passage, "text");
            String excerpt = body.length() > 160 ? body.substring(0, 160).strip() + "..." : body;
            citations.add("[" + source + "] " + title + " — " + excerpt);
        }
        return ToolResult.ok(
                Map.of("citations", List.copyOf(citations), "count", citations.size()),
                List.of("citations.ready"),
                "Cited " + citations.size() + " passage(s).");
    }

    private static String text(Map<String, Object> passage, String key) {
        Object value = passage.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new ToolExecutionException("Passage is missing '" + key + "'");
        }
        return text;
    }
}
