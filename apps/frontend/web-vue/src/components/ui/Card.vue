<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed } from 'vue'

import { cn } from '../../lib/utils'

const props = withDefaults(defineProps<{ class?: string }>(), { class: '' })

const classes = computed(() => cn('flex flex-col gap-6 rounded-lg border bg-card py-6 text-card-foreground shadow-sm', props.class))
</script>

<template>
    <div :class="classes">
        <slot />
    </div>
</template>
