package com.datastraw.roster.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Public liveness probe for uptime monitors. It deliberately performs no
 * database work; a 200 only confirms that the HTTP application is running.
 */
@RestController
public class HealthController {
    @GetMapping({"/", "/health"})
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }
}
