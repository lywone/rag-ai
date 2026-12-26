/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.document;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface ChunkRepository extends JpaRepository<ChunkEntity, Long> {

    List<ChunkEntity> findByKnowledgeBaseIdOrderByChunkNoAscIdAsc(Long knowledgeBaseId);

    List<ChunkEntity> findByDocumentIdOrderByChunkNoAscIdAsc(Long documentId);

    Optional<ChunkEntity> findByIdAndKnowledgeBaseId(Long id, Long knowledgeBaseId);

    long countByKnowledgeBaseId(Long knowledgeBaseId);

    @Transactional
    @Modifying
    @Query("delete from ChunkEntity chunk where chunk.documentId = :documentId")
    void deleteAllByDocumentId(@Param("documentId") Long documentId);
}
