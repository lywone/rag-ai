/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import com.yw.rag.ai.AiEngineException;
import com.yw.rag.ai.EmbeddingEngine;
import com.yw.rag.common.AppException;
import com.yw.rag.knowledgebase.KnowledgeBaseRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class RetrievalService {

    private final KnowledgeBaseRepository knowledgeBaseRepository;
    private final RetrievalRepository retrievalRepository;
    private final EmbeddingEngine embeddingEngine;

    public RetrievalData search(long ownerId, RetrievalSearch search) {
        validate(search);
        List<Long> knowledgeBaseIds =
                search.knowledgeBases().stream().map(RetrievalKnowledgeBase::knowledgeBaseId).toList();
        long ownedCount = knowledgeBaseRepository.countByIdInAndOwnerId(knowledgeBaseIds, ownerId);
        if (ownedCount != knowledgeBaseIds.size()) {
            throw new AppException.NotFound("知识库不存在");
        }

        float[] vector;
        try {
            vector = embeddingEngine.embedQuery(search.query());
        } catch (AiEngineException exception) {
            throw new AppException.BadRequest(exception.getMessage());
        }

        List<RetrievalRepository.RetrievalRow> rows =
                retrievalRepository.search(toVectorLiteral(vector), knowledgeBaseIds, search.topK());
        Map<Long, Double> weights = new HashMap<>();
        for (RetrievalKnowledgeBase item : search.knowledgeBases()) {
            weights.put(item.knowledgeBaseId(), item.weight());
        }

        List<RankedResult> ranked = new ArrayList<>();
        for (RetrievalRepository.RetrievalRow row : rows) {
            double rawScore = Math.min(1, Math.max(0, row.score()));
            if (rawScore < search.minScore()) {
                continue;
            }
            RetrievalResult result = new RetrievalResult(
                    row.chunkId(),
                    row.knowledgeBaseId(),
                    row.knowledgeBaseName(),
                    row.documentId(),
                    row.sourceName(),
                    row.content(),
                    Math.round(rawScore * 1_000_000d) / 1_000_000d,
                    row.metadata());
            ranked.add(new RankedResult(rawScore * weights.getOrDefault(row.knowledgeBaseId(), 1.0), result));
        }
        ranked.sort(Comparator.comparingDouble(RankedResult::weightedScore).reversed());

        List<RetrievalResult> results = ranked.stream()
                .limit(search.topK())
                .map(RankedResult::result)
                .collect(Collectors.toList());
        return new RetrievalData(search.query(), search, results);
    }

    private void validate(RetrievalSearch search) {
        long distinct = search.knowledgeBases().stream()
                .map(RetrievalKnowledgeBase::knowledgeBaseId)
                .distinct()
                .count();
        if (distinct != search.knowledgeBases().size()) {
            throw new AppException.BadRequest("知识库不能重复");
        }
    }

    private String toVectorLiteral(float[] vector) {
        StringBuilder builder = new StringBuilder(vector.length * 12).append('[');
        for (int index = 0; index < vector.length; index++) {
            if (index > 0) {
                builder.append(',');
            }
            builder.append(vector[index]);
        }
        return builder.append(']').toString();
    }

    private record RankedResult(double weightedScore, RetrievalResult result) {}
}
