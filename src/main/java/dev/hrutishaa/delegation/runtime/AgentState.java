package dev.hrutishaa.delegation.runtime;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

public final class AgentState {

    private final Map<String, Object> input = new LinkedHashMap<>();
    private final Map<String, Map<String, Object>> steps = new LinkedHashMap<>();
    private final LinkedHashSet<String> signals = new LinkedHashSet<>();
    private int invocations;
    private boolean denied;
    private boolean failed;
    private boolean blocked;
    private String denialMessage = "";
    private String failureMessage = "";
    private String blockReason = "";

    public AgentState(Map<String, Object> input) {
        if (input != null) {
            input.forEach((key, value) -> {
                if (key != null && value != null) {
                    this.input.put(key, value);
                }
            });
        }
    }

    public void beginStep() {
        invocations++;
    }

    public int invocations() {
        return invocations;
    }

    public void markDenied(String message) {
        denied = true;
        denialMessage = message == null ? "" : message;
    }

    public void markFailed(String message) {
        failed = true;
        failureMessage = message == null ? "" : message;
    }

    public void block(String reason) {
        if (!blocked) {
            blocked = true;
            blockReason = reason == null ? "" : reason;
        }
    }

    public void clearTransientFlags() {
        denied = false;
        failed = false;
        denialMessage = "";
        failureMessage = "";
    }

    public boolean denied() {
        return denied;
    }

    public boolean failed() {
        return failed;
    }

    public boolean blocked() {
        return blocked;
    }

    public String denialMessage() {
        return denialMessage;
    }

    public String failureMessage() {
        return failureMessage;
    }

    public String blockReason() {
        return blockReason;
    }

    public void recordSuccess(String stepId, Map<String, Object> output, List<String> newSignals) {
        steps.put(stepId, copy(output));
        if (newSignals != null) {
            signals.addAll(newSignals);
        }
        denied = false;
        failed = false;
        denialMessage = "";
        failureMessage = "";
    }

    public boolean hasSignal(String signal) {
        return signals.contains(signal);
    }

    public List<String> signalList() {
        return List.copyOf(signals);
    }

    public boolean written(String path) {
        Location location = locate(path);
        if (location == null) {
            return false;
        }
        if (location.input()) {
            return input.containsKey(location.key());
        }
        Map<String, Object> step = steps.get(location.stepId());
        return step != null && step.containsKey(location.key());
    }

    public Object value(String path) {
        Location location = locate(path);
        if (location == null) {
            return null;
        }
        if (location.input()) {
            return input.get(location.key());
        }
        Map<String, Object> step = steps.get(location.stepId());
        return step == null ? null : step.get(location.key());
    }

    public boolean empty(String path) {
        Object value = value(path);
        if (value == null) {
            return true;
        }
        if (value instanceof String text) {
            return text.isBlank();
        }
        if (value instanceof java.util.Collection<?> collection) {
            return collection.isEmpty();
        }
        if (value instanceof Map<?, ?> map) {
            return map.isEmpty();
        }
        return false;
    }

    public Map<String, Object> snapshot() {
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("input", Map.copyOf(input));
        output.put("stepsEntered", invocations);
        output.put("signals", List.copyOf(signals));
        output.put("steps", Map.copyOf(steps));
        return Map.copyOf(output);
    }

    private static Map<String, Object> copy(Map<String, Object> source) {
        Map<String, Object> safe = new LinkedHashMap<>();
        if (source != null) {
            source.forEach((key, value) -> {
                if (key != null && value != null) {
                    safe.put(key, value);
                }
            });
        }
        return Map.copyOf(safe);
    }

    private static Location locate(String path) {
        if (path == null) {
            return null;
        }
        if (path.startsWith("input.")) {
            String key = path.substring("input.".length());
            if (key.isEmpty() || key.indexOf('.') >= 0) {
                return null;
            }
            return new Location(true, null, key);
        }
        if (path.startsWith("steps.")) {
            String rest = path.substring("steps.".length());
            int dot = rest.indexOf('.');
            if (dot <= 0 || dot != rest.lastIndexOf('.') || dot == rest.length() - 1) {
                return null;
            }
            return new Location(false, rest.substring(0, dot), rest.substring(dot + 1));
        }
        return null;
    }

    private record Location(boolean input, String stepId, String key) {
    }
}
