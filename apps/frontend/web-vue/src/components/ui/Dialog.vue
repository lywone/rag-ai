<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { X } from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, watch } from 'vue'

import { cn } from '../../lib/utils'

const props = withDefaults(defineProps<{ class?: string; hideClose?: boolean }>(), { class: '', hideClose: false })
const open = defineModel<boolean>({ default: false })

const classes = computed(() =>
    cn(
        'absolute top-1/2 left-1/2 z-50 grid w-[calc(100%-2rem)] max-w-lg -translate-x-1/2 -translate-y-1/2 gap-4 rounded-lg border bg-background p-6 shadow-lg',
        props.class
    )
)

const close = () => {
    open.value = false
}

const handleKeyDown = (event: KeyboardEvent) => {
    if (event.key === 'Escape' && open.value) {
        close()
    }
}

watch(open, value => {
    if (typeof document === 'undefined') {
        return
    }
    document.body.style.overflow = value ? 'hidden' : ''
})

onMounted(() => window.addEventListener('keydown', handleKeyDown))

onBeforeUnmount(() => {
    window.removeEventListener('keydown', handleKeyDown)
    if (typeof document !== 'undefined') {
        document.body.style.overflow = ''
    }
})
</script>

<template>
    <Teleport to="body">
        <div v-if="open" class="fixed inset-0 z-50">
            <div class="absolute inset-0 bg-black/50" @click="close" />
            <div role="dialog" aria-modal="true" :class="classes">
                <slot />
                <button
                    v-if="!props.hideClose"
                    type="button"
                    class="absolute top-4 right-4 rounded-xs opacity-70 transition-opacity hover:opacity-100 focus:outline-none focus:ring-2 focus:ring-ring focus:ring-offset-2"
                    @click="close"
                >
                    <X class="size-4" aria-hidden="true" />
                    <span class="sr-only">关闭</span>
                </button>
            </div>
        </div>
    </Teleport>
</template>
