<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import Sheet from '../components/ui/Sheet.vue'
import { useSidebar } from '../components/ui/sidebar/use-sidebar'
import WorkspaceSidebarContent from './WorkspaceSidebarContent.vue'

const { open, openMobile, isMobile } = useSidebar()
</script>

<template>
    <Sheet v-if="isMobile" v-model="openMobile" side="left" hide-close class="w-[18rem] bg-sidebar p-0 text-sidebar-foreground">
        <span class="sr-only">工作台导航</span>
        <div class="flex h-full w-full flex-col">
            <WorkspaceSidebarContent />
        </div>
    </Sheet>

    <div
        v-else
        class="hidden h-svh shrink-0 overflow-hidden border-sidebar-border transition-[width] duration-200 ease-linear md:block"
        :class="open ? 'w-64' : 'w-0'"
    >
        <div class="flex h-full w-64 flex-col border-r border-sidebar-border bg-sidebar text-sidebar-foreground">
            <WorkspaceSidebarContent />
        </div>
    </div>
</template>
