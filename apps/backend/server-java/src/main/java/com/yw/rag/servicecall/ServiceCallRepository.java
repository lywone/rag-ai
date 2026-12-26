/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceCallRepository extends JpaRepository<ServiceCallEntity, UUID> {

    List<ServiceCallEntity> findByOwnerIdOrderByUpdatedAtDesc(Long ownerId);

    List<ServiceCallEntity> findByOwnerIdAndCapabilityOrderByUpdatedAtDesc(Long ownerId, String capability);

    Optional<ServiceCallEntity> findByIdAndOwnerId(UUID id, Long ownerId);

    long countByOwnerIdAndCapability(Long ownerId, String capability);
}
