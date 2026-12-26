/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

/**
 * 与 FastAPI 侧 RetrievalRepository 完全一致的 pgvector 检索 SQL。
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class RetrievalRepository {

    private static final String SEARCH_SQL =
            """
            WITH ranked_chunks AS (
                SELECT
                    chunk.id AS chunk_id,
                    chunk.knowledge_base_id AS knowledge_base_id,
                    knowledge_base.name AS knowledge_base_name,
                    chunk.document_id AS document_id,
                    chunk.source_name AS source_name,
                    chunk.content AS content,
                    chunk.metadata::text AS metadata_text,
                    1 - (chunk.embedding <=> CAST(?1 AS vector)) AS score,
                    ROW_NUMBER() OVER (
                        PARTITION BY chunk.knowledge_base_id
                        ORDER BY chunk.embedding <=> CAST(?1 AS vector)
                    ) AS rank
                FROM chunks chunk
                INNER JOIN knowledge_bases knowledge_base ON knowledge_base.id = chunk.knowledge_base_id
                WHERE chunk.knowledge_base_id IN (%s)
                  AND chunk.embedding IS NOT NULL
                  AND COALESCE((chunk.metadata ->> 'enabled')::boolean, TRUE)
            )
            SELECT
                chunk_id,
                knowledge_base_id,
                knowledge_base_name,
                document_id,
                source_name,
                content,
                metadata_text,
                score
            FROM ranked_chunks
            WHERE rank <= ?2
            """;

    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;

    public record RetrievalRow(
            long chunkId,
            long knowledgeBaseId,
            String knowledgeBaseName,
            long documentId,
            String sourceName,
            String content,
            Map<String, Object> metadata,
            double score) {}

    public List<RetrievalRow> search(String vectorLiteral, List<Long> knowledgeBaseIds, int topK) {
        if (knowledgeBaseIds.isEmpty()) {
            return List.of();
        }
        String placeholders =
                IntStream.range(0, knowledgeBaseIds.size()).mapToObj(index -> "?" + (index + 3)).collect(Collectors.joining(","));
        Query query = entityManager.createNativeQuery(SEARCH_SQL.formatted(placeholders));
        query.setParameter(1, vectorLiteral);
        query.setParameter(2, topK);
        for (int index = 0; index < knowledgeBaseIds.size(); index++) {
            query.setParameter(index + 3, knowledgeBaseIds.get(index));
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        List<RetrievalRow> results = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            results.add(new RetrievalRow(
                    ((Number) row[0]).longValue(),
                    ((Number) row[1]).longValue(),
                    (String) row[2],
                    ((Number) row[3]).longValue(),
                    (String) row[4],
                    (String) row[5],
                    parseMetadata((String) row[6]),
                    ((Number) row[7]).doubleValue()));
        }
        return results;
    }

    private Map<String, Object> parseMetadata(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception exception) {
            log.warn("解析切片元数据失败: {}", json, exception);
            return Map.of();
        }
    }
}
