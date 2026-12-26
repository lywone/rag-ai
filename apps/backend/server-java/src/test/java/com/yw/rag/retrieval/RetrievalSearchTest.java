/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class RetrievalSearchTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void defaultsAreAppliedAndQueryIsStripped() throws Exception {
        RetrievalSearch search = objectMapper.readValue(
                """
                {"query":"  成绩是多少？  ","knowledgeBases":[{"knowledgeBaseId":1,"weight":1}]}
                """,
                RetrievalSearch.class);

        assertThat(search.query()).isEqualTo("成绩是多少？");
        assertThat(search.topK()).isEqualTo(10);
        assertThat(search.minScore()).isZero();
        assertThat(search.denseWeight()).isEqualTo(0.5);
        assertThat(search.rerank()).isFalse();
        assertThat(search.rerankModel()).isNull();
    }

    @Test
    void rerankModelIsOmittedWhenNull() throws Exception {
        RetrievalSearch search = new RetrievalSearch(
                "成绩", List.of(new RetrievalKnowledgeBase(1, 1)), 5, 0.0, 0.5, false, null);

        assertThat(objectMapper.writeValueAsString(search)).doesNotContain("rerankModel");
    }

    @Test
    void configIsConvertedBackToSearch() throws Exception {
        RetrievalConfig config = new RetrievalConfig(
                List.of(new RetrievalKnowledgeBase(2, 0.8)), 5, 0.2, 0.5, true, "doubao-rerank");

        RetrievalSearch search = RetrievalSearch.of("成绩", config);

        assertThat(search.knowledgeBases()).hasSize(1);
        assertThat(search.topK()).isEqualTo(5);
        assertThat(search.minScore()).isEqualTo(0.2);
        assertThat(search.rerank()).isTrue();
        assertThat(search.rerankModel()).isEqualTo("doubao-rerank");
    }
}
