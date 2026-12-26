/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import type { ApiErrorResponse } from '@yw-rag-ai/contracts'

import { clearAuthSession, getAuthToken } from '../lib/auth-session'

export class ApiRequestError extends Error {
    readonly status: number

    constructor(message: string, status: number) {
        super(message)
        this.name = 'ApiRequestError'
        this.status = status
    }
}

const createHeaders = (init: RequestInit) => {
    const headers = new Headers(init.headers)
    const token = getAuthToken()

    headers.set('Accept', 'application/json')
    if (init.body && !(init.body instanceof FormData) && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json')
    }
    if (token) {
        headers.set('Authorization', `Bearer ${token}`)
    }
    return headers
}

const throwRequestError = (response: Response, payload: ApiErrorResponse | null): never => {
    if (response.status === 401) {
        clearAuthSession()
    }

    const message = Array.isArray(payload?.message) ? payload.message[0] : payload?.message
    throw new ApiRequestError(message || '请求失败，请稍后重试', response.status)
}

export async function apiRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
    const headers = createHeaders(init)

    const response = await fetch(`/api${path}`, { ...init, headers })
    const payload = (await response.json().catch(() => null)) as ApiErrorResponse | T | null

    if (!response.ok) {
        throwRequestError(response, payload as ApiErrorResponse | null)
    }

    return payload as T
}

export async function apiStream(path: string, init: RequestInit = {}): Promise<Response> {
    const response = await fetch(`/api${path}`, { ...init, headers: createHeaders(init) })
    if (!response.ok) {
        const payload = (await response.json().catch(() => null)) as ApiErrorResponse | null
        throwRequestError(response, payload)
    }
    return response
}
