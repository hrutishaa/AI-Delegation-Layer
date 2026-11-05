package dev.hrutishaa.delegation.api;

import dev.hrutishaa.delegation.orchestrator.Orchestrator;
import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.runtime.RunResult;
import dev.hrutishaa.delegation.tool.ToolDescriptor;
import dev.hrutishaa.delegation.tool.ToolRegistry;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public final class DelegationController {

    private final Orchestrator orchestrator;
    private final ToolRegistry tools;

    public DelegationController(Orchestrator orchestrator, ToolRegistry tools) {
        this.orchestrator = orchestrator;
        this.tools = tools;
    }

    @GetMapping("/playbooks")
    public List<Playbook> playbooks() {
        return orchestrator.playbooks();
    }

    @GetMapping("/playbooks/{id}")
    public Playbook playbook(@PathVariable String id) {
        return orchestrator.playbook(id);
    }

    @GetMapping("/tools")
    public List<ToolDescriptor> tools() {
        return tools.descriptors();
    }

    @PostMapping("/runs")
    public RunResult createRun(@Valid @RequestBody RunRequest request) {
        return orchestrator.run(request.playbookId(), request.input());
    }

    @GetMapping("/runs")
    public List<RunResult> runs() {
        return orchestrator.runs();
    }

    @GetMapping("/runs/{id}")
    public RunResult run(@PathVariable String id) {
        return orchestrator.get(id);
    }
}
