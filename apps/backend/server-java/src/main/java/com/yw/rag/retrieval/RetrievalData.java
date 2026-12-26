/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import java.util.List;

public record RetrievalData(String query, RetrievalSearch params, List<RetrievalResult> results) {}
