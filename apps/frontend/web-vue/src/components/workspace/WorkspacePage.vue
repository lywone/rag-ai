<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed } from 'vue'

import { cn } from '../../lib/utils'
import Separator from '../ui/Separator.vue'
import SidebarTrigger from '../ui/sidebar/SidebarTrigger.vue'

const props = withDefaults(defineProps<{ title?: string; contentClass?: string }>(), { title: '', contentClass: '' })

const contentClasses = computed(() => cn('min-h-0 flex-1 overflow-y-auto p-4 sm:p-6', props.contentClass))
</script>

<template>
    <header class="flex h-16 shrink-0 items-center gap-2 border-b border-zinc-100 px-6">
        <SidebarTrigger />
        <Separator orientation="vertical" class="mx-1 h-4" />
        <slot name="title">
            <h1 class="text-base font-medium text-zinc-500">{{ props.title }}</h1>
        </slot>
    </header>
    <div :class="contentClasses">
        <slot />
    </div>
</template>
