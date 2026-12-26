/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RetrievalSearch(
        @NotBlank(message = "请输入要检索的内容")
                @Size(max = 1500, message = "检索内容不能超过 1500 个字符")
                String query,
        @NotNull(message = "请至少选择一个知识库")
                @Size(min = 1, max = 15, message = "知识库数量必须在 1 到 15 个之间")
                List<@Valid RetrievalKnowledgeBase> knowledgeBases,
        @Min(value = 1, message = "返回数量不能小于 1") @Max(value = 50, message = "返回数量不能大于 50")
                Integer topK,
        @DecimalMin(value = "0", message = "最低分数不能小于 0")
                @DecimalMax(value = "1", message = "最低分数不能大于 1")
                Double minScore,
        @DecimalMin(value = "0", message = "向量权重不能小于 0")
                @DecimalMax(value = "1", message = "向量权重不能大于 1")
                Double denseWeight,
        Boolean rerank,
        @JsonInclude(JsonInclude.Include.NON_NULL)
                @Size(max = 100, message = "重排模型名称不能超过 100 个字符")
                String rerankModel) {

    public RetrievalSearch {
        query = query == null ? null : query.strip();
        topK = topK == null ? 10 : topK;
        minScore = minScore == null ? 0.0 : minScore;
        denseWeight = denseWeight == null ? 0.5 : denseWeight;
        rerank = rerank == null ? Boolean.FALSE : rerank;
    }

    public static RetrievalSearch of(String query, RetrievalConfig config) {
        return new RetrievalSearch(
                query,
                config.knowledgeBases(),
                config.topK(),
                config.minScore(),
                config.denseWeight(),
                config.rerank(),
                config.rerankModel());
    }

    public RetrievalConfig toConfig() {
        return new RetrievalConfig(knowledgeBases, topK, minScore, denseWeight, rerank, rerankModel);
    }
}
