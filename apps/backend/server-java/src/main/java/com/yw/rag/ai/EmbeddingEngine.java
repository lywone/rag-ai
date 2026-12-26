/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

import com.yw.rag.config.AppProperties;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class EmbeddingEngine {

    private final EmbeddingModel embeddingModel;
    private final AppProperties appProperties;

    public List<float[]> embedDocuments(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        assertConfigured("文档向量化");
        List<float[]> vectors;
        try {
            vectors = embeddingModel.embed(texts);
        } catch (Exception exception) {
            throw new AiEngineException("文档向量化服务请求失败", exception);
        }
        validate(vectors, "文档向量化服务返回了无效结果");
        return vectors;
    }

    public float[] embedQuery(String query) {
        assertConfigured("查询向量化");
        float[] vector;
        try {
            vector = embeddingModel.embed(query);
        } catch (Exception exception) {
            throw new AiEngineException("查询向量化服务请求失败", exception);
        }
        validate(List.of(vector), "查询向量化服务返回了无效结果");
        return vector;
    }

    private void validate(List<float[]> vectors, String message) {
        if (vectors == null || vectors.isEmpty()) {
            throw new AiEngineException(message);
        }
        int dimensions = -1;
        for (float[] vector : vectors) {
            if (vector == null || vector.length == 0) {
                throw new AiEngineException(message);
            }
            for (float value : vector) {
                if (!Float.isFinite(value)) {
                    throw new AiEngineException(message);
                }
            }
            if (dimensions < 0) {
                dimensions = vector.length;
            } else if (dimensions != vector.length) {
                throw new AiEngineException("文档向量化服务返回的向量维度不一致");
            }
        }
    }

    private void assertConfigured(String action) {
        if (!appProperties.ai().configured()) {
            throw new AiEngineException("未配置 OPENAI_API_KEY，无法完成" + action);
        }
    }
}
