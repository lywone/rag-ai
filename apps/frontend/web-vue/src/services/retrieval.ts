/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { RetrievalSearchInput, RetrievalSearchResponse } from '@yw-rag-ai/contracts'

import { apiRequest } from './api'

export const searchKnowledgeBases = (input: RetrievalSearchInput): Promise<RetrievalSearchResponse> =>
    apiRequest('/retrieval/search', {
        method: 'POST',
        body: JSON.stringify(input),
    })
