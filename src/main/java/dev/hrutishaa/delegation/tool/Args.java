package dev.hrutishaa.delegation.tool;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Args {

    private Args() {
    }

    public static String text(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (!(value instanceof String text) || text.isBlank()) {
            throw new ToolExecutionException("Argument '" + key + "' must be a non-blank string");
        }
        return text;
    }

    public static int limit(Map<String, Object> args, String key, int fallback) {
        Object value = args.get(key);
        int parsed = fallback;
        if (value instanceof Number number) {
            parsed = number.intValue();
        } else if (value instanceof String text && !text.isBlank()) {
            try {
                parsed = Integer.parseInt(text.trim());
            } catch (NumberFormatException exception) {
                throw new ToolExecutionException("Argument '" + key + "' must be an integer");
            }
        } else if (value != null) {
            throw new ToolExecutionException("Argument '" + key + "' must be an integer");
        }
        return Math.max(1, Math.min(parsed, 10));
    }

    public static List<Map<String, Object>> objectList(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (!(value instanceof List<?> list)) {
            throw new ToolExecutionException("Argument '" + key + "' must be a list");
        }
        List<Map<String, Object>> copy = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> map)) {
                throw new ToolExecutionException("Argument '" + key + "' must be a list of objects");
            }
            Map<String, Object> row = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                row.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            copy.add(Map.copyOf(row));
        }
        return List.copyOf(copy);
    }

    public static List<String> stringList(Map<String, Object> args, String key) {
        Object value = args.get(key);
        if (!(value instanceof List<?> list)) {
            throw new ToolExecutionException("Argument '" + key + "' must be a list");
        }
        List<String> copy = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof String text) || text.isBlank()) {
                throw new ToolExecutionException("Argument '" + key + "' must be a list of strings");
            }
            copy.add(text);
        }
        return List.copyOf(copy);
    }
}
