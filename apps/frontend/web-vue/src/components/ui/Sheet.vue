<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { X } from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted } from 'vue'

import { cn } from '../../lib/utils'

const props = withDefaults(
    defineProps<{
        side?: 'left' | 'right'
        class?: string
        hideClose?: boolean
    }>(),
    {
        side: 'right',
        class: '',
        hideClose: false,
    }
)

const open = defineModel<boolean>({ default: false })

const sideClasses = computed(() => (props.side === 'left' ? 'inset-y-0 left-0 h-full border-r' : 'inset-y-0 right-0 h-full border-l'))

const classes = computed(() => cn('fixed z-50 bg-background shadow-lg', sideClasses.value, props.class))

const close = () => {
    open.value = false
}

const handleKeyDown = (event: KeyboardEvent) => {
    if (event.key === 'Escape' && open.value) {
        close()
    }
}

onMounted(() => window.addEventListener('keydown', handleKeyDown))
onBeforeUnmount(() => window.removeEventListener('keydown', handleKeyDown))
</script>

<template>
    <Teleport to="body">
        <div v-if="open" class="fixed inset-0 z-50">
            <div class="absolute inset-0 bg-black/50" @click="close" />
            <div :class="classes">
                <slot />
                <button
                    v-if="!props.hideClose"
                    type="button"
                    class="absolute top-4 right-4 rounded-sm opacity-70 outline-none transition-opacity hover:opacity-100 focus-visible:ring-2 focus-visible:ring-ring"
                    @click="close"
                >
                    <X class="size-4" aria-hidden="true" />
                    <span class="sr-only">关闭</span>
                </button>
            </div>
        </div>
    </Teleport>
</template>
