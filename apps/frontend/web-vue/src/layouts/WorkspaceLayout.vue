<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { RouterView } from 'vue-router'

import SidebarProvider from '../components/ui/sidebar/SidebarProvider.vue'
import WorkspaceSidebar from './WorkspaceSidebar.vue'
</script>

<template>
    <SidebarProvider>
        <WorkspaceSidebar />
        <main class="relative flex h-svh min-h-svh min-w-0 flex-1 flex-col overflow-hidden bg-background">
            <RouterView />
        </main>
    </SidebarProvider>
</template>
