/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { KnowledgeBase } from '@yw-rag-ai/contracts'

export type SelectedKnowledgeBase = {
    knowledgeBase: KnowledgeBase
    weight: number
}

export type KnowledgeBaseSection = 'documents' | 'chunks'
