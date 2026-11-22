package dev.hrutishaa.delegation.orchestrator;

import dev.hrutishaa.delegation.audit.AuditSink;
import dev.hrutishaa.delegation.error.PlaybookNotFoundException;
import dev.hrutishaa.delegation.error.RunNotFoundException;
import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.playbook.PlaybookCatalog;
import dev.hrutishaa.delegation.runtime.AgentRuntime;
import dev.hrutishaa.delegation.runtime.RunResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.springframework.stereotype.Service;

/**
 * Loads the playbook for a task and runs the single agent runtime against it.
 */
@Service
public final class Orchestrator {

    private final PlaybookCatalog catalog;
    private final AgentRuntime runtime;
    private final AuditSink auditSink;
    private final ConcurrentHashMap<String, RunResult> runs = new ConcurrentHashMap<>();
    private final ConcurrentLinkedDeque<String> order = new ConcurrentLinkedDeque<>();

    public Orchestrator(PlaybookCatalog catalog, AgentRuntime runtime, AuditSink auditSink) {
        this.catalog = catalog;
        this.runtime = runtime;
        this.auditSink = auditSink;
    }

    public List<Playbook> playbooks() {
        return catalog.all();
    }

    public Playbook playbook(String id) {
        return catalog.find(id).orElseThrow(() -> new PlaybookNotFoundException(id));
    }

    public RunResult run(String playbookId, Map<String, Object> input) {
        Playbook playbook = playbook(playbookId);
        String runId = "run-" + UUID.randomUUID();
        RunResult result = runtime.run(playbook, input, runId);
        auditSink.write(result);
        runs.put(runId, result);
        order.addFirst(runId);
        return result;
    }

    public RunResult get(String runId) {
        RunResult result = runs.get(runId);
        if (result == null) {
            throw new RunNotFoundException(runId);
        }
        return result;
    }

    public List<RunResult> runs() {
        List<RunResult> listed = new ArrayList<>();
        for (String runId : order) {
            RunResult result = runs.get(runId);
            if (result != null) {
                listed.add(result);
            }
        }
        return List.copyOf(listed);
    }
}
