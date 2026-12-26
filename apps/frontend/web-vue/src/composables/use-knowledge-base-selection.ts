/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { computed, onMounted } from 'vue'

import type { SelectedKnowledgeBase } from '../lib/types'
import { useKnowledgeBaseSelectionStore } from '../stores/knowledge-base-selection'

export function useKnowledgeBaseSelection(namespace: string) {
    const store = useKnowledgeBaseSelectionStore()
    store.ensure(namespace)

    const state = computed(() => store.states[namespace]!)

    const knowledgeBases = computed(() => state.value.knowledgeBases)
    const selectedKnowledgeBases = computed(() => state.value.selectedKnowledgeBases)
    const knowledgeBasesLoading = computed(() => state.value.loading)
    const knowledgeBasesError = computed(() => state.value.error)

    const updateSelectedKnowledgeBases = (selected: SelectedKnowledgeBase[]) => {
        store.updateSelected(namespace, selected)
    }

    const reloadKnowledgeBases = () => {
        void store.load(namespace)
    }

    onMounted(() => {
        if (!state.value.loaded) {
            void store.load(namespace)
        }
    })

    return {
        knowledgeBases,
        selectedKnowledgeBases,
        knowledgeBasesLoading,
        knowledgeBasesError,
        updateSelectedKnowledgeBases,
        reloadKnowledgeBases,
    }
}
