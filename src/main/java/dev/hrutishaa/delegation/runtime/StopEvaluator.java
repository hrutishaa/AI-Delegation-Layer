package dev.hrutishaa.delegation.runtime;

import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.playbook.StopAction;
import dev.hrutishaa.delegation.playbook.StopCondition;
import dev.hrutishaa.delegation.playbook.StopConditionType;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Stop conditions are checked between steps. {@code max_steps} only blocks another step
 * from starting; finishing the last allowed step can still complete on a goal signal.
 */
@Component
public final class StopEvaluator {

    public Optional<StopDecision> beforeStep(Playbook playbook, AgentState state) {
        Optional<StopDecision> immediate = immediate(playbook, state);
        if (immediate.isPresent()) {
            return immediate;
        }
        for (StopCondition condition : playbook.stopConditions()) {
            Optional<StopDecision> decision = matchProgress(condition, state, true);
            if (decision.isPresent()) {
                return decision;
            }
        }
        return Optional.empty();
    }

    public Optional<StopDecision> afterRun(Playbook playbook, AgentState state) {
        Optional<StopDecision> immediate = immediate(playbook, state);
        if (immediate.isPresent()) {
            return immediate;
        }
        for (StopCondition condition : playbook.stopConditions()) {
            Optional<StopDecision> decision = matchProgress(condition, state, false);
            if (decision.isPresent()) {
                return decision;
            }
        }
        boolean goalDefined = playbook.stopConditions().stream()
                .anyMatch(condition -> condition.type() == StopConditionType.SIGNAL
                        && condition.action() == StopAction.COMPLETE);
        boolean goalMet = playbook.stopConditions().stream()
                .anyMatch(condition -> condition.type() == StopConditionType.SIGNAL
                        && condition.action() == StopAction.COMPLETE
                        && state.hasSignal(condition.signal()));
        if (goalDefined && !goalMet) {
            return Optional.of(StopDecision.halt("finished steps without a goal signal"));
        }
        return Optional.empty();
    }

    private Optional<StopDecision> immediate(Playbook playbook, AgentState state) {
        if (state.denied() && has(playbook, StopConditionType.TOOL_DENIED)) {
            return Optional.of(StopDecision.halt("tool denied: " + state.denialMessage()));
        }
        if (state.failed() && has(playbook, StopConditionType.TOOL_ERROR)) {
            return Optional.of(StopDecision.halt("tool error: " + state.failureMessage()));
        }
        if (state.blocked()) {
            return Optional.of(StopDecision.halt(state.blockReason()));
        }
        return Optional.empty();
    }

    private Optional<StopDecision> matchProgress(StopCondition condition, AgentState state, boolean includeBudget) {
        return switch (condition.type()) {
            case MAX_STEPS -> {
                if (includeBudget && state.invocations() >= condition.maxSteps()) {
                    yield Optional.of(StopDecision.halt(
                            "max_steps reached (" + state.invocations() + "/" + condition.maxSteps() + ")"));
                }
                yield Optional.empty();
            }
            case SIGNAL -> {
                if (state.hasSignal(condition.signal())) {
                    String reason = condition.action() == StopAction.COMPLETE
                            ? "goal signal '" + condition.signal() + "'"
                            : "halt signal '" + condition.signal() + "'";
                    yield Optional.of(new StopDecision(status(condition.action()), reason));
                }
                yield Optional.empty();
            }
            case EMPTY_RESULT -> {
                if (state.written(condition.path()) && state.empty(condition.path())) {
                    yield Optional.of(StopDecision.halt("empty result at " + condition.path()));
                }
                yield Optional.empty();
            }
            case TOOL_ERROR, TOOL_DENIED -> Optional.empty();
        };
    }

    private static boolean has(Playbook playbook, StopConditionType type) {
        return playbook.stopConditions().stream().anyMatch(condition -> condition.type() == type);
    }

    private static RunStatus status(StopAction action) {
        return action == StopAction.COMPLETE ? RunStatus.COMPLETED : RunStatus.HALTED;
    }
}
