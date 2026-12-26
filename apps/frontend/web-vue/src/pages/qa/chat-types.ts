/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { KnowledgeQaStats, RetrievalResult } from '@yw-rag-ai/contracts'

export type AssistantStage = 'retrieving' | 'reasoning' | 'answering' | 'done' | 'error'

export type ChatMessage = {
    id: number
    role: 'user' | 'assistant'
    content: string
    query?: string
    sources?: RetrievalResult[]
    thinking?: string
    stage?: AssistantStage
    stats?: KnowledgeQaStats
    retrievalCompleted?: boolean
}
