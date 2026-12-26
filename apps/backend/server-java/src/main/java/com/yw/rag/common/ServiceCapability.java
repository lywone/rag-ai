/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum ServiceCapability {
    RETRIEVAL("retrieval"),
    KNOWLEDGE_QA("knowledge_qa");

    private final String value;

    ServiceCapability(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static ServiceCapability from(String raw) {
        for (ServiceCapability capability : values()) {
            if (capability.value.equalsIgnoreCase(raw)) {
                return capability;
            }
        }
        throw new IllegalArgumentException("不支持的服务能力：" + raw);
    }
}
