package dev.hrutishaa.delegation.tool.impl;

import dev.hrutishaa.delegation.tool.Args;
import dev.hrutishaa.delegation.tool.Tool;
import dev.hrutishaa.delegation.tool.ToolResult;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public final class TicketDraftReplyTool implements Tool {

    @Override
    public String name() {
        return "ticket.draft_reply";
    }

    @Override
    public String description() {
        return "Draft a support reply from a classification. Refuses critical tickets.";
    }

    @Override
    public ToolResult invoke(Map<String, Object> arguments) {
        String ticket = Args.text(arguments, "ticket");
        String queue = Args.text(arguments, "queue");
        String priority = Args.text(arguments, "priority");
        String category = Args.text(arguments, "category");
        if ("critical".equalsIgnoreCase(priority)) {
            return ToolResult.fail("Refusing to draft a customer reply for a critical ticket");
        }
        String reply = switch (category) {
            case "billing" -> "Thanks for writing about a billing issue. This is with the "
                    + queue + " queue at " + priority
                    + " priority. We will review the charge described here: " + preview(ticket);
            case "account" -> "I can help with access. This is with the " + queue
                    + " queue. Confirm the email on the account and we will send a reset. Ticket: " + preview(ticket);
            case "how-to" -> "Here is the path we will use for this how-to. The " + queue
                    + " queue has it at " + priority + " priority. Request: " + preview(ticket);
            case "bug" -> "Thanks for the report. Engineering has it on the " + queue
                    + " queue at " + priority + " priority. We logged: " + preview(ticket);
            default -> "Thanks for the note. It is on the " + queue + " queue at " + priority
                    + " priority. Summary: " + preview(ticket);
        };
        return ToolResult.ok(
                Map.of("reply", reply, "queue", queue, "priority", priority, "category", category),
                List.of("reply.drafted"),
                "Drafted a " + category + " reply.");
    }

    private static String preview(String ticket) {
        String collapsed = ticket.strip().replaceAll("\\s+", " ");
        if (collapsed.length() <= 120) {
            return collapsed;
        }
        return collapsed.substring(0, 120).strip() + "...";
    }
}
