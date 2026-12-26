<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed } from 'vue'

import { cn } from '../../lib/utils'

const props = withDefaults(
    defineProps<{
        min?: number
        max?: number
        step?: number
        ariaLabel?: string
        class?: string
    }>(),
    {
        min: 0,
        max: 100,
        step: 1,
        ariaLabel: '',
        class: '',
    }
)

const model = defineModel<number>({ default: 0 })

const classes = computed(() => cn('h-1.5 w-full cursor-pointer appearance-none rounded-full bg-secondary accent-primary', props.class))

const handleInput = (event: Event) => {
    model.value = Number((event.target as HTMLInputElement).value)
}
</script>

<template>
    <input
        type="range"
        :min="props.min"
        :max="props.max"
        :step="props.step"
        :value="model"
        :aria-label="props.ariaLabel || undefined"
        :class="classes"
        @input="handleInput"
    />
</template>
