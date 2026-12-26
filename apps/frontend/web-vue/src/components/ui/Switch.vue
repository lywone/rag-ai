<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed } from 'vue'

import { cn } from '../../lib/utils'

const props = withDefaults(
    defineProps<{
        disabled?: boolean
        ariaLabel?: string
        class?: string
    }>(),
    {
        disabled: false,
        ariaLabel: '',
        class: '',
    }
)

const checked = defineModel<boolean>({ default: false })

const classes = computed(() =>
    cn(
        'peer inline-flex h-5 w-9 shrink-0 items-center rounded-full border-2 border-transparent shadow-sm transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-50',
        checked.value ? 'bg-primary' : 'bg-input',
        props.class
    )
)

const thumbClasses = computed(() =>
    cn(
        'pointer-events-none block size-4 rounded-full bg-background shadow-lg ring-0 transition-transform',
        checked.value ? 'translate-x-4' : 'translate-x-0'
    )
)
</script>

<template>
    <button
        type="button"
        role="switch"
        :aria-checked="checked"
        :aria-label="props.ariaLabel || undefined"
        :disabled="props.disabled"
        :class="classes"
        @click="checked = !checked"
    >
        <span :class="thumbClasses" />
    </button>
</template>
