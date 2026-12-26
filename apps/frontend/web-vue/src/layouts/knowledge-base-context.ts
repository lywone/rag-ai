/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { KnowledgeBase } from '@yw-rag-ai/contracts'
import type { InjectionKey, Ref } from 'vue'
import { inject } from 'vue'

export const KNOWLEDGE_BASE_CONTEXT: InjectionKey<Ref<KnowledgeBase>> = Symbol('knowledge-base-context')

export const useKnowledgeBaseContext = () => {
    const knowledgeBase = inject(KNOWLEDGE_BASE_CONTEXT)

    if (!knowledgeBase) {
        throw new Error('useKnowledgeBaseContext must be used within KnowledgeBaseLayout.')
    }

    return knowledgeBase
}
