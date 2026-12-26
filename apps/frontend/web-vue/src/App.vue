<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { watch } from 'vue'
import { RouterView, useRoute, useRouter } from 'vue-router'

import Toaster from './components/ui/Toaster.vue'
import { useAuthStore } from './stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

watch(
    () => auth.token,
    (token, previousToken) => {
        if (token || !previousToken) {
            return
        }

        const requiresAuth = route.matched.some(record => record.meta.requiresAuth)
        if (!requiresAuth) {
            return
        }

        void router.replace({
            path: '/account/login',
            query: { redirect: route.fullPath },
        })
    }
)
</script>

<template>
    <Toaster />
    <RouterView />
</template>
