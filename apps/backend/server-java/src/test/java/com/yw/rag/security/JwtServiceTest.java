/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yw.rag.common.AppException;
import com.yw.rag.config.AppProperties;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private JwtService jwtService() {
        return new JwtService(properties("replace-with-a-random-secret-of-at-least-32-characters"));
    }

    @Test
    void createdTokenResolvesUserId() {
        JwtService jwtService = jwtService();

        String token = jwtService.createAccessToken(7L, "lyy");

        assertThat(jwtService.parseUserId(token)).isEqualTo(7L);
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwtService = jwtService();
        String token = jwtService.createAccessToken(7L, "lyy");

        assertThatThrownBy(() -> jwtService.parseUserId(token + "tampered"))
                .isInstanceOf(AppException.Unauthorized.class)
                .hasMessage("登录状态已失效");
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = jwtService().createAccessToken(7L, "lyy");
        JwtService other = new JwtService(properties("another-secret-of-at-least-32-characters-long"));

        assertThatThrownBy(() -> other.parseUserId(token))
                .isInstanceOf(AppException.Unauthorized.class)
                .hasMessage("登录状态已失效");
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtService(properties("too-short")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("JWT_SECRET 长度不能少于 32 个字符");
    }

    private AppProperties properties(String jwtSecret) {
        return new AppProperties(
                "yw-rag-ai",
                "0.1.0",
                "http://localhost:5173",
                jwtSecret,
                86_400,
                java.nio.file.Path.of(".data/uploads"),
                52_428_800L,
                new AppProperties.Ai(null, "doubao-embedding-vision", "doubao-seed-2.1-turbo", "doubao-seed-2.1-turbo"));
    }
}
