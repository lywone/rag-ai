/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import com.yw.rag.common.ApiSuccess;
import com.yw.rag.common.AppException;
import com.yw.rag.common.ServiceCapability;
import com.yw.rag.common.SseEmitterSupport;
import com.yw.rag.knowledgeqa.KnowledgeQaService;
import com.yw.rag.retrieval.RetrievalData;
import com.yw.rag.retrieval.RetrievalSearch;
import com.yw.rag.retrieval.RetrievalService;
import com.yw.rag.security.AuthenticatedUser;
import com.yw.rag.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 服务调用管理接口，以及使用 API Key 鉴权的外部调用接口。
 */
@RestController
@RequestMapping("/api/service-calls")
@RequiredArgsConstructor
public class ServiceCallController {

    private final ServiceCallService serviceCallService;
    private final RetrievalService retrievalService;
    private final KnowledgeQaService knowledgeQaService;
    private final SseEmitterSupport sseEmitterSupport;

    @GetMapping
    public ApiSuccess<List<ServiceCallRead>> list(
            @CurrentUser AuthenticatedUser user,
            @RequestParam(name = "capability", required = false) ServiceCapability capability) {
        return ApiSuccess.of(serviceCallService.list(user.id(), capability));
    }

    @PostMapping
    public ApiSuccess<ServiceCallRead> create(
            @Valid @RequestBody CreateServiceCall body, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(serviceCallService.create(user.id(), body));
    }

    @PostMapping("/{serviceCallId}/api-keys")
    public ApiSuccess<ApiKeyRead> createApiKey(
            @PathVariable UUID serviceCallId,
            @Valid @RequestBody CreateApiKey body,
            @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(serviceCallService.createApiKey(user.id(), serviceCallId, body));
    }

    @PostMapping("/{serviceCallId}/retrieval")
    public ApiSuccess<RetrievalData> retrieve(
            @PathVariable UUID serviceCallId,
            @Valid @RequestBody ServiceRetrievalRequest body,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        ServiceCallService.AuthenticatedServiceCall context =
                serviceCallService.authenticate(serviceCallId, extractBearer(authorization));
        serviceCallService.assertCapability(context.serviceCall().capability(), ServiceCapability.RETRIEVAL);
        RetrievalSearch input = RetrievalSearch.of(body.query(), context.serviceCall().config());
        return ApiSuccess.of(retrievalService.search(context.ownerId(), input));
    }

    @PostMapping(value = "/{serviceCallId}/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamChat(
            @PathVariable UUID serviceCallId,
            @Valid @RequestBody ServiceChatRequest body,
            @RequestHeader(name = "Authorization", required = false) String authorization) {
        ServiceCallService.AuthenticatedServiceCall context =
                serviceCallService.authenticate(serviceCallId, extractBearer(authorization));
        serviceCallService.assertCapability(context.serviceCall().capability(), ServiceCapability.KNOWLEDGE_QA);

        String query = body.query() != null ? body.query().strip() : body.message().strip();
        RetrievalSearch input = RetrievalSearch.of(query, context.serviceCall().config());

        SseEmitter emitter = sseEmitterSupport.createEmitter();
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("type", "metadata");
        metadata.put("requestId", "req_" + UUID.randomUUID());
        metadata.put(
                "conversationId",
                body.conversationId() == null || body.conversationId().isBlank()
                        ? "conversation_" + UUID.randomUUID()
                        : body.conversationId());
        sseEmitterSupport.send(emitter, "metadata", metadata);
        knowledgeQaService.streamInto(emitter, context.ownerId(), input, "服务调用失败");
        return sseEmitterSupport.streamResponse(emitter);
    }

    private String extractBearer(String authorization) {
        if (authorization == null) {
            throw new AppException.Unauthorized("缺少 API Key");
        }
        int separator = authorization.indexOf(' ');
        if (separator < 0) {
            throw new AppException.Unauthorized("缺少 API Key");
        }
        String scheme = authorization.substring(0, separator);
        String token = authorization.substring(separator + 1);
        if (!"Bearer".equals(scheme) || token.isBlank()) {
            throw new AppException.Unauthorized("缺少 API Key");
        }
        return token;
    }
}
