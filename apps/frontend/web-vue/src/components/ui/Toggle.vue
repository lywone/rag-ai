<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed } from 'vue'

import { cn } from '../../lib/utils'

const props = withDefaults(
    defineProps<{
        variant?: 'default' | 'outline'
        class?: string
    }>(),
    {
        variant: 'default',
        class: '',
    }
)

const pressed = defineModel<boolean>('pressed', { default: false })

const classes = computed(() =>
    cn(
        'inline-flex items-center justify-center gap-2 rounded-md text-sm font-medium whitespace-nowrap transition-colors hover:bg-muted hover:text-muted-foreground focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring disabled:pointer-events-none disabled:opacity-50 [&_svg]:pointer-events-none [&_svg]:size-4 [&_svg]:shrink-0',
        props.variant === 'outline'
            ? 'border border-input bg-transparent shadow-sm hover:bg-accent hover:text-accent-foreground'
            : 'bg-transparent',
        pressed.value ? 'bg-accent text-accent-foreground' : '',
        props.class
    )
)
</script>

<template>
    <button type="button" :aria-pressed="pressed" :class="classes" @click="pressed = !pressed">
        <slot />
    </button>
</template>
