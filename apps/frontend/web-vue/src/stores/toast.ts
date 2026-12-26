/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

import { defineStore } from 'pinia'
import { ref } from 'vue'

export type ToastVariant = 'default' | 'destructive' | 'success'

export type ToastItem = {
    id: string
    title?: string | undefined
    description?: string | undefined
    variant: ToastVariant
    open: boolean
}

export type ToastInput = {
    title?: string
    description?: string
    variant?: ToastVariant
}

const TOAST_LIMIT = 1
const AUTO_DISMISS_DELAY = 5_000
const REMOVE_DELAY = 300

export const useToastStore = defineStore('toast', () => {
    const toasts = ref<ToastItem[]>([])
    const timers = new Map<string, ReturnType<typeof setTimeout>>()
    let count = 0

    const remove = (id: string) => {
        toasts.value = toasts.value.filter(item => item.id !== id)
        timers.delete(id)
    }

    const dismiss = (id?: string) => {
        const targets = id ? toasts.value.filter(item => item.id === id) : toasts.value
        targets.forEach(item => {
            item.open = false
            timers.set(
                `remove:${item.id}`,
                setTimeout(() => remove(item.id), REMOVE_DELAY)
            )
        })
    }

    const toast = (input: ToastInput = {}) => {
        count = (count + 1) % Number.MAX_SAFE_INTEGER
        const id = count.toString()
        const item: ToastItem = {
            id,
            title: input.title,
            description: input.description,
            variant: input.variant ?? 'default',
            open: true,
        }

        toasts.value = [item, ...toasts.value].slice(0, TOAST_LIMIT)
        timers.set(
            `dismiss:${id}`,
            setTimeout(() => dismiss(id), AUTO_DISMISS_DELAY)
        )

        return { id, dismiss: () => dismiss(id) }
    }

    return { toasts, toast, dismiss }
})
