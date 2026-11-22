package dev.hrutishaa.delegation.playbook;

import dev.hrutishaa.delegation.tool.ToolRegistry;
import org.springframework.stereotype.Component;

@Component
public final class PlaybookRuntimeCheck {

    public PlaybookRuntimeCheck(PlaybookCatalog catalog, ToolRegistry registry) {
        catalog.assertToolsRegistered(registry);
    }
}
