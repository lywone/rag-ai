<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { cn } from '../../lib/utils'
import Card from '../../components/ui/Card.vue'
import { chunkStrategies, type ChunkStrategy } from './document-model'

const model = defineModel<ChunkStrategy>({ required: true })
</script>

<template>
    <div class="grid gap-3 sm:grid-cols-2" role="radiogroup" aria-label="切分策略">
        <Card
            v-for="strategy in chunkStrategies"
            :key="strategy.value"
            :class="
                cn(
                    'gap-0 py-0 shadow-none transition-colors',
                    model === strategy.value ? 'border-primary bg-primary/5' : 'hover:border-primary/50'
                )
            "
        >
            <button
                type="button"
                role="radio"
                :aria-checked="model === strategy.value"
                class="flex min-h-28 w-full items-start gap-3 rounded-lg p-4 text-left outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2"
                @click="model = strategy.value"
            >
                <span
                    :class="
                        cn(
                            'mt-0.5 grid size-4 shrink-0 place-items-center rounded-full border',
                            model === strategy.value ? 'border-primary bg-primary text-primary-foreground' : 'border-input'
                        )
                    "
                    aria-hidden="true"
                >
                    <span v-if="model === strategy.value" class="size-1.5 rounded-full bg-current" />
                </span>
                <span class="grid gap-1">
                    <span class="text-sm font-medium">{{ strategy.label }}</span>
                    <span class="text-xs leading-5 text-muted-foreground">{{ strategy.description }}</span>
                </span>
            </button>
        </Card>
    </div>
</template>
