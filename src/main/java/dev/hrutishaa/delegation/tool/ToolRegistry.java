package dev.hrutishaa.delegation.tool;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public final class ToolRegistry {

    private final Map<String, Tool> tools;

    public ToolRegistry(List<Tool> tools) {
        Map<String, Tool> indexed = new LinkedHashMap<>();
        for (Tool tool : tools == null ? List.<Tool>of() : tools) {
            if (tool == null || tool.name() == null || tool.name().isBlank()) {
                throw new IllegalStateException("Tool name is required");
            }
            if (indexed.put(tool.name(), tool) != null) {
                throw new IllegalStateException("Duplicate tool '" + tool.name() + "'");
            }
        }
        this.tools = Map.copyOf(indexed);
    }

    public boolean registered(String name) {
        return tools.containsKey(name);
    }

    public Optional<Tool> find(String name) {
        return Optional.ofNullable(tools.get(name));
    }

    public Tool get(String name) {
        Tool tool = tools.get(name);
        if (tool == null) {
            throw new IllegalStateException("Tool '" + name + "' is not registered");
        }
        return tool;
    }

    public List<ToolDescriptor> descriptors() {
        return tools.values().stream()
                .map(tool -> new ToolDescriptor(tool.name(), tool.description()))
                .sorted(Comparator.comparing(ToolDescriptor::name))
                .toList();
    }
}
