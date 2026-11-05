package dev.hrutishaa.delegation.tool.impl;

import static org.assertj.core.api.Assertions.assertThat;

import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TicketClassifyToolTest {

    private final TicketClassifyTool tool = new TicketClassifyTool();

    @Test
    void classifiesBillingAwayFromCritical() {
        ToolResult result = tool.invoke(Map.of("ticket", "I was charged twice on my last invoice and need a refund"));

        assertThat(result.success()).isTrue();
        assertThat(result.output()).containsEntry("queue", "billing").containsEntry("priority", "medium");
        assertThat(result.signals()).contains("ticket.classified").doesNotContain("needs.escalation");
    }

    @Test
    void escalatesAnOutage() {
        ToolResult result = tool.invoke(Map.of(
                "ticket", "Production is down for all customers and we have data loss"));

        assertThat(result.output()).containsEntry("priority", "critical").containsEntry("queue", "engineering");
        assertThat(result.signals()).contains("needs.escalation");
    }

    @Test
    void draftToolRefusesCriticalTickets() {
        ToolResult result = new TicketDraftReplyTool().invoke(Map.of(
                "ticket", "Production is down",
                "queue", "engineering",
                "priority", "critical",
                "category", "outage"));

        assertThat(result.success()).isFalse();
        assertThat(result.summary()).contains("critical");
    }
}
