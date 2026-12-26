/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgebase;

import com.yw.rag.common.AppException;
import com.yw.rag.common.DeleteResult;
import com.yw.rag.document.ChunkRepository;
import com.yw.rag.document.DocumentRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class KnowledgeBaseService {

    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final DocumentRepository documentRepository;
    private final ChunkRepository chunkRepository;

    @Transactional(readOnly = true)
    public List<KnowledgeBaseRead> list(long ownerId) {
        return knowledgeBaseRepository.findByOwnerIdOrderByUpdatedAtDesc(ownerId).stream()
                .map(KnowledgeBaseRead::of)
                .toList();
    }

    @Transactional(readOnly = true)
    public KnowledgeBaseRead find(long ownerId, long knowledgeBaseId) {
        return KnowledgeBaseRead.of(requireOwned(ownerId, knowledgeBaseId));
    }

    @Transactional(readOnly = true)
    public KnowledgeBaseEntity requireOwned(long ownerId, long knowledgeBaseId) {
        return knowledgeBaseRepository
                .findByIdAndOwnerId(knowledgeBaseId, ownerId)
                .orElseThrow(() -> new AppException.NotFound("知识库不存在"));
    }

    @Transactional
    public KnowledgeBaseRead create(long ownerId, CreateKnowledgeBase body) {
        KnowledgeBaseEntity entity = new KnowledgeBaseEntity();
        entity.setOwnerId(ownerId);
        entity.setName(body.name().strip());
        entity.setDescription(normalize(body.description()));
        return KnowledgeBaseRead.of(save(entity));
    }

    @Transactional
    public KnowledgeBaseRead update(long ownerId, long knowledgeBaseId, UpdateKnowledgeBase body) {
        if (body.name() == null && body.description() == null) {
            throw new AppException.BadRequest("至少提供一个需要更新的字段");
        }
        KnowledgeBaseEntity entity = requireOwned(ownerId, knowledgeBaseId);
        if (body.name() != null) {
            entity.setName(body.name().strip());
        }
        if (body.description() != null) {
            entity.setDescription(normalize(body.description()));
        }
        return KnowledgeBaseRead.of(save(entity));
    }

    @Transactional
    public DeleteResult delete(long ownerId, long knowledgeBaseId) {
        KnowledgeBaseEntity entity = requireOwned(ownerId, knowledgeBaseId);
        knowledgeBaseRepository.delete(entity);
        return new DeleteResult((int) knowledgeBaseId);
    }

    @Transactional
    public void refreshStats(long knowledgeBaseId) {
        knowledgeBaseRepository.findById(knowledgeBaseId).ifPresent(entity -> {
            entity.setDocumentCount((int) documentRepository.countByKnowledgeBaseId(knowledgeBaseId));
            entity.setChunkCount((int) chunkRepository.countByKnowledgeBaseId(knowledgeBaseId));
            knowledgeBaseRepository.save(entity);
        });
    }

    private KnowledgeBaseEntity save(KnowledgeBaseEntity entity) {
        try {
            return knowledgeBaseRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            throw new AppException.Conflict("知识库名称已存在");
        }
    }

    private String normalize(String description) {
        if (description == null) {
            return null;
        }
        String stripped = description.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}
