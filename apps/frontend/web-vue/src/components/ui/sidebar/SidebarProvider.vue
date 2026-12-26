<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, provide, ref } from 'vue'

import { SIDEBAR_KEY } from './use-sidebar'

const MOBILE_BREAKPOINT = 768

const open = ref(true)
const openMobile = ref(false)
const isMobile = ref(typeof window === 'undefined' ? false : window.innerWidth < MOBILE_BREAKPOINT)

const state = computed(() => (open.value ? 'expanded' : 'collapsed'))

const toggleSidebar = () => {
    if (isMobile.value) {
        openMobile.value = !openMobile.value
        return
    }

    open.value = !open.value
}

provide(SIDEBAR_KEY, { state, open, openMobile, isMobile, toggleSidebar })

let mediaQuery: MediaQueryList | undefined
const updateIsMobile = () => {
    isMobile.value = window.innerWidth < MOBILE_BREAKPOINT
}

const handleKeyDown = (event: KeyboardEvent) => {
    if (event.key === 'b' && (event.metaKey || event.ctrlKey)) {
        event.preventDefault()
        toggleSidebar()
    }
}

onMounted(() => {
    updateIsMobile()
    mediaQuery = window.matchMedia?.(`(max-width: ${MOBILE_BREAKPOINT - 1}px)`)
    mediaQuery?.addEventListener('change', updateIsMobile)
    window.addEventListener('keydown', handleKeyDown)
})

onBeforeUnmount(() => {
    mediaQuery?.removeEventListener('change', updateIsMobile)
    window.removeEventListener('keydown', handleKeyDown)
})
</script>

<template>
    <div class="flex min-h-svh w-full bg-sidebar">
        <slot />
    </div>
</template>
