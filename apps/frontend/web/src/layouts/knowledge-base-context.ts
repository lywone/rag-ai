/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { KnowledgeBase } from '@yw-rag-ai/contracts'
import { useOutletContext } from 'react-router-dom'

export type KnowledgeBaseOutletContext = {
    knowledgeBase: KnowledgeBase
}

export const useKnowledgeBaseContext = () => useOutletContext<KnowledgeBaseOutletContext>()
