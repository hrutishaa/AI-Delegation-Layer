package dev.hrutishaa.delegation.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.hrutishaa.delegation.corpus.CorpusStore;
import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.playbook.PlaybookLoader;
import dev.hrutishaa.delegation.runtime.AgentRuntime;
import dev.hrutishaa.delegation.runtime.ArgumentBinder;
import dev.hrutishaa.delegation.runtime.PlaybookToolSelector;
import dev.hrutishaa.delegation.runtime.StopEvaluator;
import dev.hrutishaa.delegation.runtime.ToolSelector;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolGuard;
import dev.hrutishaa.delegation.tool.ToolRegistry;
import dev.hrutishaa.delegation.tool.impl.BriefComposeTool;
import dev.hrutishaa.delegation.tool.impl.CodeLookupTool;
import dev.hrutishaa.delegation.tool.impl.CodeReviewTool;
import dev.hrutishaa.delegation.tool.impl.KnowledgeCiteTool;
import dev.hrutishaa.delegation.tool.impl.KnowledgeSearchTool;
import dev.hrutishaa.delegation.tool.impl.TicketClassifyTool;
import dev.hrutishaa.delegation.tool.impl.TicketDraftReplyTool;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

public final class RuntimeHarness {

    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-04-01T00:00:00Z"), ZoneOffset.UTC);

    private RuntimeHarness() {
    }

    public static AgentRuntime runtime(ToolSelector selector, Tool... tools) {
        ToolRegistry registry = new ToolRegistry(List.of(tools));
        return runtime(registry, selector);
    }

    public static AgentRuntime realTools() {
        CorpusStore corpus = new CorpusStore(new ObjectMapper());
        ToolRegistry registry = new ToolRegistry(List.of(
                new KnowledgeSearchTool(corpus),
                new KnowledgeCiteTool(),
                new BriefComposeTool(),
                new CodeLookupTool(corpus),
                new CodeReviewTool(),
                new TicketClassifyTool(),
                new TicketDraftReplyTool()));
        return runtime(registry, new PlaybookToolSelector(registry));
    }

    public static Playbook load(String filename, String body) {
        return new PlaybookLoader().load(
                new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)),
                filename);
    }

    public static Playbook shipped(String filename) {
        String path = "playbooks/" + filename;
        InputStream input = RuntimeHarness.class.getClassLoader().getResourceAsStream(path);
        if (input == null) {
            throw new IllegalStateException("Missing " + path);
        }
        try (input) {
            return new PlaybookLoader().load(input, filename);
        } catch (java.io.IOException exception) {
            throw new IllegalStateException("Could not read " + path, exception);
        }
    }

    public static AgentRuntime runtime(ToolRegistry registry, ToolSelector selector) {
        return new AgentRuntime(
                registry,
                new ToolGuard(registry),
                selector,
                new StopEvaluator(),
                new ArgumentBinder(),
                CLOCK);
    }
}
