/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiKeyRepository extends JpaRepository<ApiKeyEntity, UUID> {

    List<ApiKeyEntity> findByServiceCallIdOrderByCreatedAtAsc(UUID serviceCallId);

    Optional<ApiKeyEntity> findByServiceCallIdAndKey(UUID serviceCallId, String key);

    long countByServiceCallId(UUID serviceCallId);
}
