<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { X } from 'lucide-vue-next'

import { cn } from '../../lib/utils'
import type { ToastVariant } from '../../stores/toast'
import { useToastStore } from '../../stores/toast'

const store = useToastStore()

const variantClasses: Record<ToastVariant, string> = {
    default: 'border bg-background text-foreground',
    destructive: 'destructive border-destructive bg-destructive text-destructive-foreground',
    success: 'success border-success bg-success text-success-foreground',
}

const toastClass = (variant: ToastVariant) =>
    cn(
        'group pointer-events-auto relative flex w-full items-center justify-between gap-2 overflow-hidden rounded-md border p-4 pr-6 shadow-lg',
        variantClasses[variant]
    )
</script>

<template>
    <Teleport to="body">
        <div
            class="fixed top-0 z-[100] flex max-h-screen w-full flex-col-reverse p-4 sm:right-0 sm:bottom-0 sm:top-auto sm:flex-col md:max-w-[420px]"
        >
            <div v-for="item in store.toasts" :key="item.id" :class="toastClass(item.variant)">
                <div class="grid gap-1">
                    <p v-if="item.title" class="text-sm font-semibold">{{ item.title }}</p>
                    <p v-if="item.description" class="text-sm opacity-90">{{ item.description }}</p>
                </div>
                <button
                    type="button"
                    class="absolute top-1 right-1 rounded-md p-1 text-foreground/50 opacity-0 transition-opacity group-hover:opacity-100 hover:text-foreground focus:opacity-100 focus:outline-none"
                    @click="store.dismiss(item.id)"
                >
                    <X class="size-4" aria-hidden="true" />
                    <span class="sr-only">关闭</span>
                </button>
            </div>
        </div>
    </Teleport>
</template>
