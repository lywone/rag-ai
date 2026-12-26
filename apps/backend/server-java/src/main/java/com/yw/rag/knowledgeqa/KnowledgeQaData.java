/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgeqa;

import com.yw.rag.retrieval.RetrievalResult;
import com.yw.rag.retrieval.RetrievalSearch;
import java.util.List;

public record KnowledgeQaData(
        String query, String answer, List<RetrievalResult> sources, RetrievalSearch params) {}
