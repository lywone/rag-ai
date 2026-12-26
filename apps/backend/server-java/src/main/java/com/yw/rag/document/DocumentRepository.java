/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.document;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<DocumentEntity, Long> {

    List<DocumentEntity> findByKnowledgeBaseIdOrderByUpdatedAtDesc(Long knowledgeBaseId);

    Optional<DocumentEntity> findByIdAndKnowledgeBaseId(Long id, Long knowledgeBaseId);

    long countByKnowledgeBaseId(Long knowledgeBaseId);
}
