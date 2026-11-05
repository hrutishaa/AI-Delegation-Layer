package dev.hrutishaa.delegation.runtime;

import dev.hrutishaa.delegation.audit.AuditKind;
import dev.hrutishaa.delegation.audit.AuditLog;
import dev.hrutishaa.delegation.error.InvalidInputException;
import dev.hrutishaa.delegation.playbook.InputSpec;
import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.playbook.PlaybookStep;
import dev.hrutishaa.delegation.tool.ToolGuard;
import dev.hrutishaa.delegation.tool.ToolNotAllowedException;
import dev.hrutishaa.delegation.tool.ToolRegistry;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * One runtime for every job. The playbook supplies the goal, the allowlist, the steps,
 * and the stop conditions. This class does not special-case research, coding, or support.
 */
@Component
public final class AgentRuntime {

    private static final Logger log = LoggerFactory.getLogger(AgentRuntime.class);
    private static final int MAX_INPUT_LENGTH = 10_000;

    private final ToolRegistry registry;
    private final ToolGuard guard;
    private final ToolSelector selector;
    private final StopEvaluator stops;
    private final ArgumentBinder binder;
    private final Clock clock;

    public AgentRuntime(
            ToolRegistry registry,
            ToolGuard guard,
            ToolSelector selector,
            StopEvaluator stops,
            ArgumentBinder binder,
            Clock clock) {
        this.registry = registry;
        this.guard = guard;
        this.selector = selector;
        this.stops = stops;
        this.binder = binder;
        this.clock = clock;
    }

    public RunResult run(Playbook playbook, Map<String, Object> input, String runId) {
        Map<String, Object> safeInput = input == null ? Map.of() : input;
        validateInputs(playbook, safeInput);

        AgentState state = new AgentState(safeInput);
        AuditLog audit = new AuditLog(runId, clock);
        record(audit, AuditKind.PLAYBOOK_LOADED, null, null,
                "Loaded playbook '" + playbook.id() + "' for task type '" + playbook.taskType() + "'",
                Map.of(
                        "goal", playbook.goal(),
                        "version", playbook.version(),
                        "toolsAllowed", playbook.toolsAllowed()));

        RunStatus status = RunStatus.COMPLETED;
        String reason = "all playbook steps finished";
        boolean stopped = false;

        for (PlaybookStep step : playbook.steps()) {
            Optional<StopDecision> decision = stops.beforeStep(playbook, state);
            if (decision.isPresent()) {
                status = decision.get().status();
                reason = decision.get().reason();
                stopped = true;
                record(audit, AuditKind.STOP, step.id(), null, reason, stopDetail(status, state));
                break;
            }
            state.clearTransientFlags();
            state.beginStep();

            String toolName;
            try {
                toolName = selector.select(playbook, step, state);
            } catch (RuntimeException exception) {
                String message = messageOf(exception);
                reject(step, state, false, message);
                record(audit, AuditKind.TOOL_ERROR, step.id(), null, message, Map.of());
                continue;
            }

            record(audit, AuditKind.DECISION, step.id(), toolName,
                    "Step '" + step.id() + "' selected '" + toolName + "'. " + step.instruction(),
                    Map.of("allowlisted", playbook.allows(toolName), "required", step.required()));

            try {
                guard.check(playbook, toolName);
            } catch (ToolNotAllowedException exception) {
                reject(step, state, true, exception.getMessage());
                record(audit, AuditKind.TOOL_DENIED, step.id(), toolName, exception.getMessage(),
                        Map.of("reason", exception.reason().name()));
                continue;
            }

            Map<String, Object> arguments;
            try {
                arguments = binder.bind(step.args(), state);
            } catch (BindingException exception) {
                reject(step, state, false, exception.getMessage());
                record(audit, AuditKind.TOOL_ERROR, step.id(), toolName, exception.getMessage(), Map.of());
                continue;
            }

            try {
                ToolResult result = registry.get(toolName).invoke(arguments);
                if (!result.success()) {
                    reject(step, state, false, result.summary());
                    record(audit, AuditKind.TOOL_ERROR, step.id(), toolName, result.summary(),
                            Map.of("arguments", arguments));
                    continue;
                }
                state.recordSuccess(step.id(), result.output(), result.signals());
                Map<String, Object> detail = new LinkedHashMap<>();
                detail.put("arguments", arguments);
                detail.put("output", result.output());
                detail.put("signals", result.signals());
                record(audit, AuditKind.TOOL_RESULT, step.id(), toolName, result.summary(), detail);
            } catch (RuntimeException exception) {
                String message = messageOf(exception);
                reject(step, state, false, message);
                record(audit, AuditKind.TOOL_ERROR, step.id(), toolName, message, Map.of("arguments", arguments));
            }
        }

        if (!stopped) {
            Optional<StopDecision> decision = stops.afterRun(playbook, state);
            if (decision.isPresent()) {
                status = decision.get().status();
                reason = decision.get().reason();
            }
            record(audit, AuditKind.STOP, null, null, reason, stopDetail(status, state));
        }

        return new RunResult(runId, playbook.id(), status, reason, state.snapshot(), audit.entries());
    }

    private void record(AuditLog audit, AuditKind kind, String stepId, String tool, String message, Map<String, Object> detail) {
        audit.add(kind, stepId, tool, message, detail);
        log.info("run={} kind={} step={} tool={} {}", audit.runId(), kind, stepId, tool, message);
    }

    private static void reject(PlaybookStep step, AgentState state, boolean denied, String message) {
        if (denied) {
            state.markDenied(message);
        } else {
            state.markFailed(message);
        }
        if (step.required()) {
            state.block("required step '" + step.id() + "' did not run: " + message);
        }
    }

    private static Map<String, Object> stopDetail(RunStatus status, AgentState state) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("status", status.name());
        detail.put("stepsEntered", state.invocations());
        detail.put("signals", state.signalList());
        return detail;
    }

    private static void validateInputs(Playbook playbook, Map<String, Object> input) {
        List<String> missing = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        for (InputSpec spec : playbook.inputs()) {
            Object value = input.get(spec.name());
            if (!spec.required() && value == null) {
                continue;
            }
            if (spec.required() && value == null) {
                missing.add(spec.name());
                continue;
            }
            if (!(value instanceof String text) || text.isBlank()) {
                invalid.add(spec.name());
                continue;
            }
            if (text.length() > MAX_INPUT_LENGTH) {
                throw new InvalidInputException("Input too long: " + spec.name(), List.of(spec.name()));
            }
        }
        if (!missing.isEmpty()) {
            throw new InvalidInputException("Missing required input: " + String.join(", ", missing), missing);
        }
        if (!invalid.isEmpty()) {
            throw new InvalidInputException("Input must be non-blank text: " + String.join(", ", invalid), invalid);
        }
    }

    private static String messageOf(RuntimeException exception) {
        return exception.getMessage() == null || exception.getMessage().isBlank()
                ? exception.getClass().getSimpleName()
                : exception.getMessage();
    }
}
