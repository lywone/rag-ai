/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum ChunkStrategy {
    INTELLIGENT("intelligent"),
    LENGTH("length"),
    PAGE("page"),
    HEADING("heading");

    private final String value;

    ChunkStrategy(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static ChunkStrategy from(String raw) {
        for (ChunkStrategy strategy : values()) {
            if (strategy.value.equalsIgnoreCase(raw)) {
                return strategy;
            }
        }
        throw new IllegalArgumentException("不支持的切片策略：" + raw);
    }
}
