package dev.hrutishaa.delegation.playbook;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PlaybookValidator {

    private static final String SLUG = "^[a-z][a-z0-9-]{0,63}$";
    private static final String STEP_ID = "^[a-z][a-z0-9_]{0,40}$";
    private static final String TOOL_NAME = "^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$";
    private static final String INPUT_NAME = "^[A-Za-z][A-Za-z0-9_]*$";
    private static final String SIGNAL = "^[a-z][a-z0-9_.]*$";

    private final String source;

    private PlaybookValidator(String source) {
        this.source = source;
    }

    static Playbook validate(Playbook playbook, String source) {
        new PlaybookValidator(source).check(playbook);
        return playbook;
    }

    private void check(Playbook playbook) {
        require(playbook.id().matches(SLUG), "id must be a lowercase slug");
        require(!playbook.name().isBlank(), "name is required");
        require(playbook.taskType().matches(SLUG), "taskType must be a lowercase slug");
        require(!playbook.version().isBlank() && playbook.version().length() <= 32, "version is required");
        require(!playbook.goal().isBlank(), "goal is required");
        require(playbook.goal().length() <= 600, "goal is too long");

        if (playbook.toolsAllowed().isEmpty()) {
            fail("toolsAllowed must not be empty");
        }
        Set<String> allowed = new LinkedHashSet<>();
        for (String tool : playbook.toolsAllowed()) {
            require(tool.matches(TOOL_NAME), "tool name '" + tool + "' is invalid");
            if (!allowed.add(tool)) {
                fail("duplicate tool '" + tool + "'");
            }
        }

        Map<String, InputSpec> inputs = new LinkedHashMap<>();
        for (InputSpec input : playbook.inputs()) {
            require(input.name().matches(INPUT_NAME), "input name '" + input.name() + "' is invalid");
            if (inputs.put(input.name(), input) != null) {
                fail("duplicate input '" + input.name() + "'");
            }
        }

        if (playbook.steps().isEmpty()) {
            fail("steps must not be empty");
        }
        if (playbook.steps().size() > 50) {
            fail("a playbook may have at most 50 steps");
        }

        List<String> order = new ArrayList<>();
        Set<String> stepIds = new LinkedHashSet<>();
        for (PlaybookStep step : playbook.steps()) {
            require(step.id().matches(STEP_ID), "step id '" + step.id() + "' is invalid");
            if (!stepIds.add(step.id())) {
                fail("duplicate step id '" + step.id() + "'");
            }
            order.add(step.id());
            if (step.instruction().isBlank()) {
                fail("step '" + step.id() + "' instruction is required");
            }
        }

        for (int index = 0; index < playbook.steps().size(); index++) {
            PlaybookStep step = playbook.steps().get(index);
            checkTool(step, allowed);
            for (Map.Entry<String, Object> entry : step.args().entrySet()) {
                require(entry.getKey().matches(INPUT_NAME),
                        "step '" + step.id() + "' argument name '" + entry.getKey() + "' is invalid");
                if (entry.getValue() instanceof String template) {
                    checkTemplate(step.id(), template, inputs.keySet(), order, index);
                }
            }
        }

        if (playbook.stopConditions().isEmpty()) {
            fail("stopConditions must not be empty");
        }
        int maxStepsConditions = 0;
        Set<String> signals = new HashSet<>();
        for (StopCondition condition : playbook.stopConditions()) {
            if (condition.type() == null) {
                fail("stop condition type is required");
            }
            if (condition.action() == null) {
                fail("stop condition action is required");
            }
            switch (condition.type()) {
                case MAX_STEPS -> {
                    maxStepsConditions++;
                    if (condition.maxSteps() == null || condition.maxSteps() < 1 || condition.maxSteps() > 50) {
                        fail("maxSteps must be between 1 and 50");
                    }
                    require(condition.action() == StopAction.HALT, "max_steps action must be halt");
                }
                case SIGNAL -> {
                    if (condition.signal() == null || !condition.signal().matches(SIGNAL)) {
                        fail("signal is required and must be a lowercase token");
                    }
                    if (!signals.add(condition.signal())) {
                        fail("duplicate signal '" + condition.signal() + "'");
                    }
                }
                case EMPTY_RESULT -> {
                    require(condition.action() == StopAction.HALT, "empty_result action must be halt");
                    checkResultPath(condition.path(), inputs.keySet(), stepIds);
                }
                case TOOL_ERROR -> require(condition.action() == StopAction.HALT, "tool_error action must be halt");
                case TOOL_DENIED -> require(condition.action() == StopAction.HALT, "tool_denied action must be halt");
            }
        }
        if (maxStepsConditions > 1) {
            fail("duplicate max_steps condition");
        }
    }

    private void checkTool(PlaybookStep step, Set<String> allowed) {
        if (step.tool().isBlank()) {
            fail("step '" + step.id() + "' tool is required");
        }
        if ("auto".equals(step.tool())) {
            return;
        }
        if (!step.tool().matches(TOOL_NAME)) {
            fail("step '" + step.id() + "' tool name is invalid");
        }
        if (!allowed.contains(step.tool())) {
            fail("step '" + step.id() + "' tool '" + step.tool() + "' is not on the allowlist");
        }
    }

    private void checkTemplate(String stepId, String template, Set<String> inputs, List<String> order, int index) {
        for (String expression : TemplatePaths.expressions(template)) {
            TemplatePaths.invalidReason(expression).ifPresent(reason -> fail("step '" + stepId + "' " + reason));
            if (TemplatePaths.isInput(expression)) {
                String key = TemplatePaths.inputKey(expression);
                if (!inputs.contains(key)) {
                    fail("step '" + stepId + "' references unknown input '" + key + "'");
                }
                continue;
            }
            String referenced = TemplatePaths.stepId(expression);
            int referencedIndex = order.indexOf(referenced);
            if (referencedIndex < 0) {
                fail("step '" + stepId + "' references unknown step '" + referenced + "'");
            }
            if (referencedIndex >= index) {
                fail("step '" + stepId + "' references steps." + referenced + " before that step has run");
            }
        }
    }

    private void checkResultPath(String path, Set<String> inputs, Set<String> stepIds) {
        if (path == null || path.isBlank()) {
            fail("path is required");
        }
        TemplatePaths.invalidReason(path).ifPresent(this::fail);
        if (TemplatePaths.isInput(path)) {
            String key = TemplatePaths.inputKey(path);
            if (!inputs.contains(key)) {
                fail("empty_result references unknown input '" + key + "'");
            }
            return;
        }
        String stepId = TemplatePaths.stepId(path);
        if (!stepIds.contains(stepId)) {
            fail("empty_result references unknown step '" + stepId + "'");
        }
    }

    private void require(boolean condition, String message) {
        if (!condition) {
            fail(message);
        }
    }

    private void fail(String message) {
        throw new PlaybookException(source + ": " + message);
    }
}
