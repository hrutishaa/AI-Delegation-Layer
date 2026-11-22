package dev.hrutishaa.delegation.tool;

import java.util.Map;

public interface Tool {

    String name();

    String description();

    ToolResult invoke(Map<String, Object> arguments);
}
