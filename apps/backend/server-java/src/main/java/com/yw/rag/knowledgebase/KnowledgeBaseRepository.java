/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgebase;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface KnowledgeBaseRepository extends JpaRepository<KnowledgeBaseEntity, Long> {

    List<KnowledgeBaseEntity> findByOwnerIdOrderByUpdatedAtDesc(Long ownerId);

    Optional<KnowledgeBaseEntity> findByIdAndOwnerId(Long id, Long ownerId);

    long countByIdInAndOwnerId(Collection<Long> ids, Long ownerId);
}
