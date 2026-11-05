package dev.hrutishaa.delegation.playbook;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record PlaybookStep(
        String id,
        String instruction,
        String tool,
        Map<String, Object> args,
        boolean required) {

    public PlaybookStep {
        if (id == null) {
            id = "";
        }
        if (instruction == null) {
            instruction = "";
        }
        if (tool == null) {
            tool = "";
        }
        if (args == null) {
            args = Map.of();
        } else {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<String, Object> entry : args.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) {
                    throw new PlaybookException("step '" + id + "' has a null argument");
                }
                copy.put(entry.getKey(), entry.getValue());
            }
            args = Collections.unmodifiableMap(copy);
        }
    }
}
