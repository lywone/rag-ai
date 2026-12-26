/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { KnowledgeBase } from '@yw-rag-ai/contracts'
import { defineStore } from 'pinia'
import { reactive } from 'vue'

import { getStoredUsername } from '../lib/auth-session'
import type { SelectedKnowledgeBase } from '../lib/types'
import { ApiRequestError } from '../services/api'
import { listKnowledgeBases } from '../services/knowledge-bases'

const MAX_KNOWLEDGE_BASES = 15

type NamespaceState = {
    knowledgeBases: KnowledgeBase[]
    selectedKnowledgeBases: SelectedKnowledgeBase[]
    loading: boolean
    error: string
    loaded: boolean
}

const getStorageKey = (namespace: string) => `yw-rag-ai:${namespace}:knowledge-bases:${getStoredUsername() || 'current-user'}`

const getErrorMessage = (error: unknown) => (error instanceof ApiRequestError ? error.message : '请求失败，请稍后重试')

const readSelected = (namespace: string) => {
    try {
        const value = JSON.parse(localStorage.getItem(getStorageKey(namespace)) ?? '[]') as unknown
        if (!Array.isArray(value)) {
            return []
        }

        const selected: Array<{ knowledgeBaseId: number; weight: number }> = []
        const ids = new Set<number>()
        for (const item of value) {
            if (!item || typeof item !== 'object') {
                continue
            }
            const { knowledgeBaseId, weight } = item as { knowledgeBaseId?: unknown; weight?: unknown }
            if (!Number.isInteger(knowledgeBaseId) || typeof weight !== 'number' || weight < 0.1 || weight > 1) {
                continue
            }
            const id = knowledgeBaseId as number
            if (!ids.has(id)) {
                selected.push({ knowledgeBaseId: id, weight })
                ids.add(id)
            }
            if (selected.length === MAX_KNOWLEDGE_BASES) {
                break
            }
        }
        return selected
    } catch {
        return []
    }
}

const persistSelected = (namespace: string, selected: SelectedKnowledgeBase[]) => {
    localStorage.setItem(
        getStorageKey(namespace),
        JSON.stringify(selected.map(item => ({ knowledgeBaseId: item.knowledgeBase.id, weight: item.weight })))
    )
}

export const useKnowledgeBaseSelectionStore = defineStore('knowledge-base-selection', () => {
    const states = reactive<Record<string, NamespaceState>>({})

    const ensure = (namespace: string) => {
        if (!states[namespace]) {
            states[namespace] = {
                knowledgeBases: [],
                selectedKnowledgeBases: [],
                loading: true,
                error: '',
                loaded: false,
            }
        }
        return states[namespace]
    }

    const load = async (namespace: string) => {
        const state = ensure(namespace)
        state.loading = true
        state.error = ''
        try {
            const response = await listKnowledgeBases()
            const restored = readSelected(namespace).flatMap(saved => {
                const knowledgeBase = response.data.find(item => item.id === saved.knowledgeBaseId)
                return knowledgeBase ? [{ knowledgeBase, weight: saved.weight }] : []
            })
            state.knowledgeBases = response.data
            state.selectedKnowledgeBases = restored
            state.loaded = true
            persistSelected(namespace, restored)
        } catch (error) {
            state.error = getErrorMessage(error)
        } finally {
            state.loading = false
        }
    }

    const updateSelected = (namespace: string, selected: SelectedKnowledgeBase[]) => {
        const state = ensure(namespace)
        state.selectedKnowledgeBases = selected
        persistSelected(namespace, selected)
    }

    return { states, ensure, load, updateSelected }
})
