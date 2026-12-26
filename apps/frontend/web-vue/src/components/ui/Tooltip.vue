<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
defineProps<{ content: string }>()
</script>

<template>
    <span class="group relative inline-flex">
        <slot />
        <span
            class="pointer-events-none absolute top-full left-1/2 z-50 mt-1.5 -translate-x-1/2 whitespace-nowrap rounded-md bg-primary px-3 py-1.5 text-xs text-primary-foreground opacity-0 shadow-md transition-opacity group-hover:opacity-100"
        >
            {{ content }}
        </span>
    </span>
</template>
