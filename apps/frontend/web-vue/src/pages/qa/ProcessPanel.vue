<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { ChevronDown, ChevronUp } from 'lucide-vue-next'
import type { Component } from 'vue'
import { ref } from 'vue'

import Button from '../../components/ui/Button.vue'
import Card from '../../components/ui/Card.vue'

const props = withDefaults(
    defineProps<{
        icon: Component
        title: string
        defaultOpen?: boolean
    }>(),
    { defaultOpen: true }
)

const open = ref(props.defaultOpen)
</script>

<template>
    <Card class="gap-0 overflow-hidden border-0 bg-muted/60 py-0 shadow-none">
        <Button
            variant="ghost"
            class="h-auto w-full justify-start rounded-none px-4 py-3 text-left font-normal hover:bg-muted/80"
            :aria-label="`${open ? '收起' : '展开'}${props.title}`"
            :aria-expanded="open"
            @click="open = !open"
        >
            <div class="grid size-7 shrink-0 place-items-center rounded-md bg-background text-muted-foreground">
                <component :is="props.icon" class="size-4" aria-hidden="true" />
            </div>
            <div class="min-w-0 flex-1">
                <div class="flex min-w-0 items-center gap-2">
                    <p class="truncate text-sm font-medium">{{ props.title }}</p>
                    <span class="truncate text-sm text-muted-foreground">
                        <slot name="summary" />
                    </span>
                </div>
            </div>
            <ChevronUp v-if="open" class="shrink-0" aria-hidden="true" />
            <ChevronDown v-else class="shrink-0" aria-hidden="true" />
        </Button>
        <div v-if="open" class="px-4 py-4">
            <slot />
        </div>
    </Card>
</template>
