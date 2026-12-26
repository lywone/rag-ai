<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import Button from '../../components/ui/Button.vue'
import Input from '../../components/ui/Input.vue'
import Label from '../../components/ui/Label.vue'
import { ApiRequestError } from '../../services/api'
import { login, register } from '../../services/auth'
import { useAuthStore } from '../../stores/auth'
import { useToastStore } from '../../stores/toast'
import TaiJiEffect from './TaiJiEffect.vue'
import WorldEffect from './WorldEffect.vue'

type AuthMode = 'login' | 'register'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const toastStore = useToastStore()

const mode = ref<AuthMode>('login')
const username = ref('')
const password = ref('')
const isSubmitting = ref(false)
const errors = reactive({ username: '', password: '' })

const getSafeRedirect = () => {
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : null
    const isAuthRoute = redirect?.startsWith('/account/login')

    return redirect?.startsWith('/') && !redirect.startsWith('//') && !isAuthRoute ? redirect : '/knowledge-bases'
}

const validate = () => {
    errors.username = ''
    errors.password = ''

    const normalizedUsername = username.value.trim()
    if (!normalizedUsername) {
        errors.username = '请输入用户名'
    } else if (normalizedUsername.length < 3) {
        errors.username = '用户名至少需要 3 个字符'
    }

    if (!password.value) {
        errors.password = '请输入密码'
    } else if (password.value.length < 8) {
        errors.password = '密码至少需要 8 个字符'
    }

    return !errors.username && !errors.password
}

const clearErrors = () => {
    errors.username = ''
    errors.password = ''
}

const handleSubmit = async () => {
    if (!validate()) {
        return
    }

    const credentials = { username: username.value.trim(), password: password.value }
    isSubmitting.value = true

    try {
        if (mode.value === 'login') {
            const response = await login(credentials)
            auth.save(response.data.access_token, response.data.user)
            toastStore.toast({ variant: 'success', title: '登录成功' })
            await router.replace(getSafeRedirect())
            return
        }

        await register(credentials)
        toastStore.toast({ title: '注册成功，请前往登录' })
        mode.value = 'login'
    } catch (error) {
        toastStore.toast({
            variant: 'destructive',
            title: mode.value === 'login' ? '登录失败' : '注册失败',
            description: error instanceof ApiRequestError ? error.message : '请稍后重试',
        })
    } finally {
        isSubmitting.value = false
    }
}

const switchMode = (nextMode: AuthMode) => {
    clearErrors()
    mode.value = nextMode
}
</script>

<template>
    <div class="container relative grid h-screen w-full max-w-none grid-cols-2 flex-row items-center justify-end !min-w-[1300px]">
        <div class="relative flex h-full flex-col bg-muted p-10 text-white dark:border-r">
            <div class="relative z-20 flex items-center text-lg font-medium">
                <svg
                    xmlns="http://www.w3.org/2000/svg"
                    viewBox="0 0 24 24"
                    fill="none"
                    stroke="currentColor"
                    stroke-width="2"
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    class="mr-2 h-6 w-6"
                >
                    <path d="M15 6v12a3 3 0 1 0 3-3H6a3 3 0 1 0 3 3V6a3 3 0 1 0-3 3h12a3 3 0 1 0-3-3" />
                </svg>
                YW
            </div>
            <div class="relative z-20 mt-auto">
                <blockquote class="space-y-2">
                    <p class="mb-8 text-4xl">&ldquo;让每一份知识都可检索，让每一次回答都有依据&rdquo;</p>
                    <footer class="text-sm">@合一</footer>
                </blockquote>
            </div>
        </div>

        <TaiJiEffect />
        <WorldEffect yi="yin" />
        <WorldEffect yi="yang" />

        <div class="lg:p-8">
            <div class="flex items-center justify-center">
                <div class="mx-auto grid w-[350px] gap-6">
                    <div class="grid gap-2 text-center">
                        <h1 class="mb-8 text-3xl font-bold">YW知识库</h1>
                    </div>

                    <form @submit.prevent="handleSubmit">
                        <div class="[&>*+*]:mt-2">
                            <div>
                                <Label for="auth-username" :class="errors.username ? 'text-destructive' : ''">用户名</Label>
                                <Input
                                    id="auth-username"
                                    v-model="username"
                                    class="mt-2"
                                    placeholder="请输入用户名"
                                    autocomplete="username"
                                    @update:model-value="errors.username = ''"
                                />
                                <p v-if="errors.username" class="mt-2 text-[0.8rem] font-medium text-destructive">
                                    {{ errors.username }}
                                </p>
                            </div>
                            <div class="mt-2">
                                <Label for="auth-password" :class="errors.password ? 'text-destructive' : ''">密码</Label>
                                <Input
                                    id="auth-password"
                                    v-model="password"
                                    class="mt-2"
                                    type="password"
                                    placeholder="请输入密码"
                                    autocomplete="current-password"
                                    @update:model-value="errors.password = ''"
                                />
                                <p v-if="errors.password" class="mt-2 text-[0.8rem] font-medium text-destructive">
                                    {{ errors.password }}
                                </p>
                            </div>
                        </div>

                        <Button type="submit" class="mt-4 w-full" :disabled="isSubmitting">
                            {{ mode === 'login' ? '登录' : '注册' }}
                        </Button>
                    </form>

                    <div v-if="mode === 'login'" class="text-center text-sm">
                        没有账号?
                        <Button variant="link" @click="switchMode('register')">注册</Button>
                    </div>
                    <div v-else class="text-center text-sm">
                        已有账号?
                        <Button variant="link" @click="switchMode('login')">登录</Button>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>
