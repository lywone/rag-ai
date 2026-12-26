/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        String name,
        String version,
        String corsOrigin,
        String jwtSecret,
        long jwtExpiresInSeconds,
        Path documentStoragePath,
        long maxUploadSizeBytes,
        Ai ai) {

    public record Ai(String apiKey, String embeddingModel, String chatModel, String visionModel) {

        public boolean configured() {
            return apiKey != null && !apiKey.isBlank();
        }
    }
}
