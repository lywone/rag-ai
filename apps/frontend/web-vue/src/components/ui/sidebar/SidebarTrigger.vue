<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { PanelLeft } from 'lucide-vue-next'
import { computed } from 'vue'

import { cn } from '../../../lib/utils'
import Button from '../Button.vue'
import Tooltip from '../Tooltip.vue'
import { useSidebar } from './use-sidebar'

const props = withDefaults(defineProps<{ class?: string }>(), { class: '' })

const { state, isMobile, openMobile, toggleSidebar } = useSidebar()

const isOpen = computed(() => (isMobile.value ? openMobile.value : state.value === 'expanded'))
const label = computed(() => (isOpen.value ? '收起侧栏' : '展开侧栏'))
</script>

<template>
    <Tooltip :content="label">
        <Button variant="ghost" size="icon" :class="cn('size-7', props.class)" :aria-label="label" @click="toggleSidebar">
            <PanelLeft />
        </Button>
    </Tooltip>
</template>
