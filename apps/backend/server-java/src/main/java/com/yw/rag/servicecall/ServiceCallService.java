/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yw.rag.common.AppException;
import com.yw.rag.common.ServiceCapability;
import com.yw.rag.knowledgebase.KnowledgeBaseRepository;
import com.yw.rag.retrieval.RetrievalConfig;
import com.yw.rag.retrieval.RetrievalKnowledgeBase;
import com.yw.rag.user.UserEntity;
import com.yw.rag.user.UserRepository;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ServiceCallService {

    private static final int MAX_SERVICE_CALLS_PER_CAPABILITY = 5;
    private static final int MAX_API_KEYS_PER_SERVICE = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ServiceCallRepository serviceCallRepository;
    private final ApiKeyRepository apiKeyRepository;
    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public record AuthenticatedServiceCall(ServiceCallRead serviceCall, long ownerId) {}

    public List<ServiceCallRead> list(long ownerId, ServiceCapability capability) {
        List<ServiceCallEntity> entities = capability == null
                ? serviceCallRepository.findByOwnerIdOrderByUpdatedAtDesc(ownerId)
                : serviceCallRepository.findByOwnerIdAndCapabilityOrderByUpdatedAtDesc(ownerId, capability.getValue());
        return entities.stream().map(this::toRead).toList();
    }

    public ServiceCallRead create(long ownerId, CreateServiceCall body) {
        if (serviceCallRepository.countByOwnerIdAndCapability(ownerId, body.capability().getValue())
                >= MAX_SERVICE_CALLS_PER_CAPABILITY) {
            throw new AppException.BadRequest("每类服务调用最多创建 5 个");
        }
        List<Long> knowledgeBaseIds =
                body.config().knowledgeBases().stream().map(RetrievalKnowledgeBase::knowledgeBaseId).toList();
        if (knowledgeBaseRepository.countByIdInAndOwnerId(knowledgeBaseIds, ownerId) != knowledgeBaseIds.size()) {
            throw new AppException.NotFound("知识库不存在");
        }

        ServiceCallEntity entity = new ServiceCallEntity();
        entity.setOwnerId(ownerId);
        entity.setCapability(body.capability().getValue());
        entity.setName(body.name().strip());
        entity.setDescription(normalize(body.description()));
        entity.setConfig(objectMapper.convertValue(body.config(), new TypeReference<Map<String, Object>>() {}));
        return toRead(serviceCallRepository.saveAndFlush(entity));
    }

    public ApiKeyRead createApiKey(long ownerId, UUID serviceCallId, CreateApiKey body) {
        serviceCallRepository
                .findByIdAndOwnerId(serviceCallId, ownerId)
                .orElseThrow(() -> new AppException.NotFound("服务调用不存在"));
        if (apiKeyRepository.countByServiceCallId(serviceCallId) >= MAX_API_KEYS_PER_SERVICE) {
            throw new AppException.BadRequest("每个服务调用最多创建 5 个 API Key");
        }
        String creator = userRepository.findById(ownerId).map(UserEntity::getUsername).orElse("");

        ApiKeyEntity entity = new ApiKeyEntity();
        entity.setServiceCallId(serviceCallId);
        entity.setName(body.name());
        entity.setKey("mk_" + generateKey());
        entity.setCreator(creator);
        return ApiKeyRead.of(apiKeyRepository.saveAndFlush(entity));
    }

    public AuthenticatedServiceCall authenticate(UUID serviceCallId, String apiKey) {
        apiKeyRepository
                .findByServiceCallIdAndKey(serviceCallId, apiKey)
                .orElseThrow(() -> new AppException.Unauthorized("API Key 无效"));
        ServiceCallEntity serviceCall = serviceCallRepository
                .findById(serviceCallId)
                .orElseThrow(() -> new AppException.Unauthorized("服务调用不存在"));
        return new AuthenticatedServiceCall(toRead(serviceCall), serviceCall.getOwnerId());
    }

    public void assertCapability(ServiceCapability actual, ServiceCapability expected) {
        if (actual != expected) {
            throw new AppException.NotFound("服务调用不存在");
        }
    }

    private ServiceCallRead toRead(ServiceCallEntity entity) {
        RetrievalConfig config =
                objectMapper.convertValue(entity.getConfig(), RetrievalConfig.class);
        List<ApiKeyRead> apiKeys = apiKeyRepository.findByServiceCallIdOrderByCreatedAtAsc(entity.getId()).stream()
                .map(ApiKeyRead::of)
                .toList();
        return new ServiceCallRead(
                entity.getId(),
                ServiceCapability.from(entity.getCapability()),
                entity.getName(),
                entity.getDescription(),
                config,
                apiKeys,
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private String generateKey() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String normalize(String description) {
        if (description == null) {
            return null;
        }
        String stripped = description.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
