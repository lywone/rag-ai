/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgeqa;

import com.yw.rag.common.ApiSuccess;
import com.yw.rag.common.SseEmitterSupport;
import com.yw.rag.retrieval.RetrievalSearch;
import com.yw.rag.security.AuthenticatedUser;
import com.yw.rag.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/knowledge-qa")
@RequiredArgsConstructor
public class KnowledgeQaController {

    private final KnowledgeQaService knowledgeQaService;
    private final SseEmitterSupport sseEmitterSupport;

    @PostMapping("/chat")
    public ApiSuccess<KnowledgeQaData> chat(
            @Valid @RequestBody RetrievalSearch body, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(knowledgeQaService.chat(user.id(), body));
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> stream(
            @Valid @RequestBody RetrievalSearch body, @CurrentUser AuthenticatedUser user) {
        return sseEmitterSupport.streamResponse(knowledgeQaService.stream(user.id(), body));
    }
}
