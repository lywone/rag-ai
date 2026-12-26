<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { ChevronDown } from 'lucide-vue-next'
import { computed } from 'vue'

import { cn } from '../../lib/utils'

export type SelectOption = {
    value: string
    label: string
}

const props = withDefaults(
    defineProps<{
        options: SelectOption[]
        placeholder?: string
        ariaLabel?: string
        class?: string
    }>(),
    {
        placeholder: '',
        ariaLabel: '',
        class: '',
    }
)

const model = defineModel<string>({ default: '' })

const classes = computed(() =>
    cn(
        'flex h-9 w-full appearance-none items-center justify-between gap-2 rounded-md border border-input bg-transparent px-3 py-2 pr-8 text-sm whitespace-nowrap shadow-sm outline-none focus-visible:ring-1 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50',
        props.class
    )
)

const handleChange = (event: Event) => {
    model.value = (event.target as HTMLSelectElement).value
}
</script>

<template>
    <div class="relative">
        <select :value="model" :aria-label="props.ariaLabel || undefined" :class="classes" @change="handleChange">
            <option v-if="props.placeholder" value="" disabled>{{ props.placeholder }}</option>
            <option v-for="option in props.options" :key="option.value" :value="option.value">{{ option.label }}</option>
        </select>
        <ChevronDown class="pointer-events-none absolute top-1/2 right-3 size-4 -translate-y-1/2 opacity-50" aria-hidden="true" />
    </div>
</template>
