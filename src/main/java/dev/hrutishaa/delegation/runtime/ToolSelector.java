package dev.hrutishaa.delegation.runtime;

import dev.hrutishaa.delegation.playbook.Playbook;
import dev.hrutishaa.delegation.playbook.PlaybookStep;

public interface ToolSelector {

    String select(Playbook playbook, PlaybookStep step, AgentState state);
}
