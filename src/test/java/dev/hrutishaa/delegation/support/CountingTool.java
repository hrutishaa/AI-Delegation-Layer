package dev.hrutishaa.delegation.support;

import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public final class CountingTool implements Tool {

    private final String name;
    private final String description;
    private final ToolResult result;
    private final AtomicInteger calls = new AtomicInteger();

    public CountingTool(String name, String description, ToolResult result) {
        this.name = name;
        this.description = description;
        this.result = result;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public String description() {
        return description;
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        calls.incrementAndGet();
        return result;
    }

    public int calls() {
        return calls.get();
    }
}
