<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { Database, LogOut, MessageCircleQuestion, SearchCode } from 'lucide-vue-next'
import type { Component } from 'vue'
import { computed } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'

import { useSidebar } from '../components/ui/sidebar/use-sidebar'
import { useAuthStore } from '../stores/auth'
import { useToastStore } from '../stores/toast'
import { logout } from '../services/auth'

type NavigationItem = {
    label: string
    to: string
    icon: Component
}

const navigationItems: NavigationItem[] = [
    { label: '知识库', to: '/knowledge-bases', icon: Database },
    { label: '检索调试', to: '/debug', icon: SearchCode },
    { label: '知识问答', to: '/qa', icon: MessageCircleQuestion },
]

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const toastStore = useToastStore()
const { isMobile, openMobile } = useSidebar()

const username = computed(() => auth.displayName)
const userInitial = computed(() => username.value.slice(0, 1).toUpperCase())

const isActive = (item: NavigationItem) =>
    route.path === item.to || (item.to === '/knowledge-bases' && route.path.startsWith('/knowledge-bases/'))

const closeMobileSidebar = () => {
    if (isMobile.value) {
        openMobile.value = false
    }
}

const handleLogout = () => {
    const redirect = route.fullPath

    void logout().catch(() => undefined)
    auth.clear()
    toastStore.toast({ title: '退出登录' })
    void router.replace({ path: '/account/login', query: { redirect } })
}
</script>

<template>
    <div class="flex h-full w-full flex-col">
        <div class="flex flex-col gap-2 p-2">
            <div class="flex h-14 items-center px-2 lg:h-[60px]">
                <RouterLink
                    to="/knowledge-bases"
                    class="flex min-w-0 items-center gap-2"
                    aria-label="YW知识库首页"
                    @click="closeMobileSidebar"
                >
                    <img src="/logo.png" alt="" class="size-8 shrink-0 rounded-lg" />
                    <span class="truncate text-lg font-semibold">YW知识库</span>
                </RouterLink>
            </div>
        </div>

        <div class="flex min-h-0 flex-1 flex-col gap-2 overflow-auto">
            <div class="relative flex w-full min-w-0 flex-col p-2">
                <div class="flex h-8 shrink-0 items-center rounded-md px-2 text-xs font-medium text-sidebar-foreground/70">工作台</div>
                <ul class="flex w-full min-w-0 flex-col gap-1">
                    <li v-for="item in navigationItems" :key="item.to" class="relative">
                        <RouterLink
                            :to="item.to"
                            :data-active="isActive(item) ? 'true' : 'false'"
                            class="flex h-8 w-full items-center gap-2 overflow-hidden rounded-md p-2 text-left text-sm text-sidebar-foreground outline-none transition-colors hover:bg-sidebar-accent hover:text-sidebar-accent-foreground focus-visible:ring-2 data-[active=true]:bg-sidebar-accent data-[active=true]:font-medium data-[active=true]:text-sidebar-accent-foreground"
                            @click="closeMobileSidebar"
                        >
                            <component :is="item.icon" />
                            <span class="truncate">{{ item.label }}</span>
                        </RouterLink>
                    </li>
                </ul>
            </div>
        </div>

        <div class="flex flex-col gap-2 p-2">
            <ul class="flex w-full min-w-0 flex-col gap-1">
                <li class="relative">
                    <div class="flex h-12 items-center gap-3 px-2">
                        <div class="relative flex size-8 shrink-0 overflow-hidden rounded-full">
                            <span class="flex size-full items-center justify-center rounded-full bg-muted text-xs font-medium">
                                {{ userInitial }}
                            </span>
                        </div>
                        <div class="min-w-0 leading-tight">
                            <p class="truncate text-sm font-medium">{{ username }}</p>
                            <p class="truncate text-xs text-muted-foreground">YW</p>
                        </div>
                    </div>
                </li>
                <li class="relative">
                    <button
                        type="button"
                        class="mt-1 inline-flex h-8 w-full items-center justify-center gap-2 rounded-md border border-input bg-background px-3 text-xs font-medium shadow-sm transition-colors hover:bg-accent hover:text-accent-foreground"
                        @click="handleLogout"
                    >
                        <LogOut class="size-4" aria-hidden="true" />
                        退出登录
                    </button>
                </li>
            </ul>
        </div>
    </div>
</template>
