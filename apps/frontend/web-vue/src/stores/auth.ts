/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { AuthUser } from '@yw-rag-ai/contracts'
import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import { AUTH_SESSION_CHANGED_EVENT, clearAuthSession, getAuthToken, getStoredUsername, saveAuthSession } from '../lib/auth-session'

export const useAuthStore = defineStore('auth', () => {
    const token = ref<string | null>(getAuthToken())
    const username = ref<string | null>(getStoredUsername())

    const isAuthenticated = computed(() => Boolean(token.value))
    const displayName = computed(() => username.value?.trim() || 'YW用户')

    const syncFromStorage = () => {
        token.value = getAuthToken()
        username.value = getStoredUsername()
    }

    const save = (nextToken: string, user: AuthUser) => {
        saveAuthSession(nextToken, user)
        syncFromStorage()
    }

    const clear = () => {
        clearAuthSession()
        syncFromStorage()
    }

    if (typeof window !== 'undefined') {
        window.addEventListener(AUTH_SESSION_CHANGED_EVENT, syncFromStorage)
    }

    return { token, username, isAuthenticated, displayName, save, clear, syncFromStorage }
})
