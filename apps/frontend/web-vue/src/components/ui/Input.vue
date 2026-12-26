<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed, useAttrs } from 'vue'

import { cn } from '../../lib/utils'

defineOptions({ inheritAttrs: false })

const props = withDefaults(defineProps<{ type?: string; class?: string }>(), { type: 'text', class: '' })
const model = defineModel<any>()
const attrs = useAttrs()

const restAttrs = computed(() => {
    const { class: _class, ...rest } = attrs
    return rest
})

const classes = computed(() =>
    cn(
        'flex h-9 w-full rounded-md border border-input bg-transparent px-3 py-1 text-base shadow-sm transition-colors file:border-0 file:bg-transparent file:text-sm file:font-medium file:text-foreground placeholder:text-muted-foreground focus-visible:outline-none focus-visible:ring-1 focus-visible:ring-ring disabled:cursor-not-allowed disabled:opacity-50 md:text-sm',
        props.class
    )
)

const handleInput = (event: Event) => {
    const raw = (event.target as HTMLInputElement).value
    model.value = props.type === 'number' && raw !== '' ? Number(raw) : raw
}
</script>

<template>
    <input v-bind="restAttrs" :type="props.type" :value="model" :class="classes" @input="handleInput" />
</template>
