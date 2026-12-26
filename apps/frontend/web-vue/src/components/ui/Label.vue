<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed } from 'vue'

import { cn } from '../../lib/utils'

const props = withDefaults(defineProps<{ class?: string }>(), { class: '' })
const classes = computed(() => cn('text-sm font-medium leading-none', props.class))
</script>

<template>
    <label :class="classes">
        <slot />
    </label>
</template>
