package dev.hrutishaa.delegation.api;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class HomeController {

    @GetMapping("/")
    public Map<String, String> index() {
        return Map.of(
                "service", "ai-delegation-layer",
                "playbooks", "/api/playbooks",
                "tools", "/api/tools",
                "runs", "/api/runs",
                "health", "/actuator/health");
    }
}
