<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed, useAttrs } from 'vue'

import { cn } from '../../lib/utils'

defineOptions({ inheritAttrs: false })

const props = withDefaults(defineProps<{ class?: string }>(), { class: '' })
const model = defineModel<any>()
const attrs = useAttrs()

const restAttrs = computed(() => {
    const { class: _class, ...rest } = attrs
    return rest
})

const classes = computed(() =>
    cn(
        'flex min-h-16 w-full rounded-md border border-input bg-transparent px-3 py-2 text-base shadow-sm transition-colors placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50 md:text-sm',
        props.class
    )
)

const handleInput = (event: Event) => {
    model.value = (event.target as HTMLTextAreaElement).value
}
</script>

<template>
    <textarea v-bind="restAttrs" :value="model" :class="classes" @input="handleInput" />
</template>
