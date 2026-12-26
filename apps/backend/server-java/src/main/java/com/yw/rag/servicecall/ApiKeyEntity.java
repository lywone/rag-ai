/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.servicecall;

import com.yw.rag.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "api_keys")
public class ApiKeyEntity extends BaseEntity {

    @Id
    @Column(name = "id", columnDefinition = "uuid")
    private UUID id;

    @Column(name = "service_call_id", nullable = false, columnDefinition = "uuid")
    private UUID serviceCallId;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "key", nullable = false, length = 100)
    private String key;

    @Column(nullable = false, length = 50)
    private String creator;

    @PrePersist
    void assignIdentity() {
        if (id == null) {
            id = UUID.randomUUID();
        }
    }
}
