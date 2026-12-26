/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.common;

import com.yw.rag.config.AppProperties;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HealthController {

    private final AppProperties appProperties;

    @GetMapping({"/api/health", "/health"})
    public Map<String, String> health() {
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put("status", "ok");
        payload.put("service", appProperties.name());
        payload.put("version", appProperties.version());
        return payload;
    }
}
