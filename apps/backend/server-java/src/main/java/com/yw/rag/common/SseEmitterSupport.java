/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.common;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 与 FastAPI 端保持一致的 SSE 帧格式：event: &lt;type&gt; / data: &lt;json&gt;
 */
@Component
@RequiredArgsConstructor
public class SseEmitterSupport {

    public static final long DEFAULT_TIMEOUT_MILLIS = 5 * 60 * 1000L;

    private final ObjectMapper objectMapper;

    public SseEmitter createEmitter() {
        return new SseEmitter(DEFAULT_TIMEOUT_MILLIS);
    }

    public void send(SseEmitter emitter, String type, Object payload) {
        try {
            emitter.send(SseEmitter.event().name(type).data(toJson(payload)));
        } catch (IOException | IllegalStateException exception) {
            throw new IllegalStateException("SSE 推送失败", exception);
        }
    }

    public String toJson(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("JSON 序列化失败", exception);
        }
    }

    public ResponseEntity<SseEmitter> streamResponse(SseEmitter emitter) {
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_EVENT_STREAM)
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-transform")
                .header(HttpHeaders.CONNECTION, "keep-alive")
                .body(emitter);
    }
}
