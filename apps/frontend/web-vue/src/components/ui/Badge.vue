<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed } from 'vue'

import { cn } from '../../lib/utils'

type BadgeVariant = 'default' | 'secondary' | 'destructive' | 'outline'

const props = withDefaults(
    defineProps<{
        variant?: BadgeVariant
        class?: string
    }>(),
    {
        variant: 'default',
        class: '',
    }
)

const variantClasses: Record<BadgeVariant, string> = {
    default: 'border-transparent bg-primary text-primary-foreground',
    secondary: 'border-transparent bg-secondary text-secondary-foreground',
    destructive: 'border-transparent bg-destructive text-destructive-foreground',
    outline: 'text-foreground',
}

const classes = computed(() =>
    cn(
        'inline-flex w-fit shrink-0 items-center justify-center gap-1 overflow-hidden rounded-md border px-2 py-0.5 text-xs font-medium whitespace-nowrap transition-[color,box-shadow] [&>svg]:pointer-events-none [&>svg]:size-3',
        variantClasses[props.variant],
        props.class
    )
)
</script>

<template>
    <span :class="classes">
        <slot />
    </span>
</template>
