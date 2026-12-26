<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { ServiceCall, ServiceCallConfig, ServiceCapability } from '@yw-rag-ai/contracts'
import { Braces, ChevronRight, Copy, KeyRound, LoaderCircle, Plus } from 'lucide-vue-next'
import { computed, onMounted, ref, watch } from 'vue'

import { ApiRequestError } from '../../services/api'
import { createServiceApiKey, createServiceCall, listServiceCalls } from '../../services/service-calls'
import { useToastStore } from '../../stores/toast'
import Badge from '../ui/Badge.vue'
import Button from '../ui/Button.vue'
import Card from '../ui/Card.vue'
import Dialog from '../ui/Dialog.vue'
import Input from '../ui/Input.vue'
import Label from '../ui/Label.vue'
import Sheet from '../ui/Sheet.vue'
import Textarea from '../ui/Textarea.vue'

const props = withDefaults(
    defineProps<{
        capability: ServiceCapability
        capabilityName: string
        defaultServiceName: string
        defaultServiceDescription: string
        config: ServiceCallConfig
        sampleQuery: string
        disabled?: boolean
    }>(),
    {
        disabled: false,
    }
)

const MAX_SERVICE_CALLS = 5

const toastStore = useToastStore()

const createServiceOpen = ref(false)
const apiSheetOpen = ref(false)
const createApiKeyOpen = ref(false)
const serviceCalls = ref<ServiceCall[]>([])
const selectedServiceId = ref<string>()
const selectedApiKeyId = ref<string>()
const serviceCallsLoading = ref(true)
const serviceCreating = ref(false)
const apiKeyCreating = ref(false)
const error = ref('')
const serviceName = ref(props.defaultServiceName)
const serviceDescription = ref(props.defaultServiceDescription)
const apiKeyName = ref('默认 API Key')
const newApiKeyName = ref('')

const getErrorMessage = (requestError: unknown) => (requestError instanceof ApiRequestError ? requestError.message : '请求失败，请稍后重试')

const loadServiceCalls = async () => {
    serviceCallsLoading.value = true
    error.value = ''
    try {
        const response = await listServiceCalls(props.capability)
        serviceCalls.value = response.data
    } catch (requestError) {
        error.value = getErrorMessage(requestError)
    } finally {
        serviceCallsLoading.value = false
    }
}

onMounted(() => {
    void loadServiceCalls()
})

watch(
    () => props.capability,
    () => {
        void loadServiceCalls()
    }
)

const primaryServiceCall = computed(() => serviceCalls.value[0])
const selectedServiceCall = computed(
    () => serviceCalls.value.find(serviceCall => serviceCall.id === selectedServiceId.value) ?? primaryServiceCall.value
)
const selectedApiKey = computed(
    () => selectedServiceCall.value?.apiKeys.find(apiKey => apiKey.id === selectedApiKeyId.value) ?? selectedServiceCall.value?.apiKeys[0]
)

const getEndpoint = (serviceCall: ServiceCall, capability: ServiceCapability) =>
    capability === 'retrieval' ? `/api/service-calls/${serviceCall.id}/retrieval` : `/api/service-calls/${serviceCall.id}/chat/stream`

const endpoint = computed(() => (selectedServiceCall.value ? getEndpoint(selectedServiceCall.value, props.capability) : ''))
const requestBody = computed(() => (props.capability === 'retrieval' ? { query: props.sampleQuery } : { message: props.sampleQuery }))
const curl = computed(() => {
    if (!selectedServiceCall.value) {
        return ''
    }

    return [
        `curl${props.capability === 'knowledge_qa' ? ' -N' : ''} -X POST "${endpoint.value}"`,
        '  -H "Content-Type: application/json"',
        `  -H "Authorization: Bearer ${selectedApiKey.value?.key ?? '<API_KEY>'}"`,
        `  -d '${JSON.stringify(requestBody.value)}'`,
    ].join(' \\\n')
})

const openServiceDetails = (serviceCall: ServiceCall) => {
    selectedServiceId.value = serviceCall.id
    selectedApiKeyId.value = serviceCall.apiKeys[0]?.id
    apiSheetOpen.value = true
}

const handleCreateService = async () => {
    if (
        !serviceName.value.trim() ||
        !apiKeyName.value.trim() ||
        props.disabled ||
        serviceCreating.value ||
        serviceCalls.value.length >= MAX_SERVICE_CALLS
    ) {
        return
    }

    serviceCreating.value = true
    error.value = ''
    try {
        const serviceResponse = await createServiceCall({
            capability: props.capability,
            name: serviceName.value.trim(),
            description: serviceDescription.value.trim(),
            config: props.config,
        })
        const apiKeyResponse = await createServiceApiKey(serviceResponse.data.id, { name: apiKeyName.value.trim() })
        serviceCalls.value = [{ ...serviceResponse.data, apiKeys: [apiKeyResponse.data] }, ...serviceCalls.value]
        createServiceOpen.value = false
        toastStore.toast({ title: '服务调用创建成功', description: '已生成 API Key 和调用配置' })
    } catch (requestError) {
        error.value = getErrorMessage(requestError)
    } finally {
        serviceCreating.value = false
    }
}

const handleCreateApiKey = async () => {
    if (!selectedServiceCall.value || !newApiKeyName.value.trim() || apiKeyCreating.value) {
        return
    }

    const target = selectedServiceCall.value
    apiKeyCreating.value = true
    error.value = ''
    try {
        const response = await createServiceApiKey(target.id, { name: newApiKeyName.value.trim() })
        serviceCalls.value = serviceCalls.value.map(serviceCall =>
            serviceCall.id === target.id ? { ...serviceCall, apiKeys: [...serviceCall.apiKeys, response.data] } : serviceCall
        )
        selectedApiKeyId.value = response.data.id
        newApiKeyName.value = ''
        createApiKeyOpen.value = false
        toastStore.toast({ title: 'API Key 创建成功' })
    } catch (requestError) {
        error.value = getErrorMessage(requestError)
    } finally {
        apiKeyCreating.value = false
    }
}

const copyApiKey = () => {
    if (!selectedApiKey.value) {
        return
    }
    void navigator.clipboard?.writeText(selectedApiKey.value.key)
    toastStore.toast({ title: 'API Key 已复制' })
}
</script>

<template>
    <Card class="gap-4 py-5 shadow-none">
        <div class="grid gap-2 px-5">
            <div class="flex items-center gap-2 text-sm leading-none font-semibold">
                <Braces class="size-4" aria-hidden="true" />
                API 化
            </div>
            <p class="text-sm text-muted-foreground">
                将当前{{ props.capabilityName }}配置发布为服务调用，最多创建 {{ MAX_SERVICE_CALLS }} 个（{{ serviceCalls.length }}/{{
                    MAX_SERVICE_CALLS
                }}）
            </p>
        </div>
        <div class="grid gap-3 px-5">
            <div v-if="serviceCallsLoading" class="flex items-center gap-2 rounded-md bg-muted/40 p-3 text-sm text-muted-foreground">
                <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                正在加载服务调用
            </div>
            <div v-else-if="serviceCalls.length > 0" class="grid gap-2" aria-label="服务调用列表">
                <Button
                    v-for="serviceCall in serviceCalls"
                    :key="serviceCall.id"
                    variant="outline"
                    class="h-auto justify-between gap-3 p-3 text-left"
                    :aria-label="`查看服务 ${serviceCall.name}`"
                    @click="openServiceDetails(serviceCall)"
                >
                    <span class="min-w-0 truncate text-sm font-medium">{{ serviceCall.name }}</span>
                    <span class="flex shrink-0 items-center gap-2">
                        <Badge variant="secondary">{{ serviceCall.apiKeys.length }} 个 Key</Badge>
                        <ChevronRight class="size-4 text-muted-foreground" aria-hidden="true" />
                    </span>
                </Button>
            </div>
            <div v-else class="rounded-md border border-dashed p-3 text-sm text-muted-foreground">暂无服务调用</div>

            <div v-if="error" class="flex items-center justify-between gap-2 text-xs text-destructive" role="alert">
                <span class="truncate">{{ error }}</span>
                <Button variant="ghost" size="sm" @click="loadServiceCalls">重试</Button>
            </div>

            <div class="grid gap-2 sm:grid-cols-2">
                <Button
                    size="sm"
                    :disabled="props.disabled || serviceCreating || serviceCalls.length >= MAX_SERVICE_CALLS"
                    @click="createServiceOpen = true"
                >
                    <LoaderCircle v-if="serviceCreating" class="animate-spin" aria-hidden="true" />
                    <Plus v-else aria-hidden="true" />
                    创建服务
                </Button>
                <Button
                    size="sm"
                    variant="outline"
                    :disabled="!primaryServiceCall"
                    @click="primaryServiceCall && openServiceDetails(primaryServiceCall)"
                >
                    API 调用
                </Button>
            </div>
        </div>
    </Card>

    <Dialog v-model="createServiceOpen">
        <div class="flex flex-col gap-2 text-center sm:text-left">
            <p class="text-lg leading-none font-semibold">创建服务调用</p>
            <p class="text-sm text-muted-foreground">将当前{{ props.capabilityName }}配置发布为可通过 API 调用的知识服务。</p>
        </div>
        <div class="grid gap-4">
            <div class="grid gap-2">
                <Label :for="`${props.capability}-service-name`">服务调用名称</Label>
                <Input :id="`${props.capability}-service-name`" v-model="serviceName" :maxlength="100" />
            </div>
            <div class="grid gap-2">
                <Label :for="`${props.capability}-service-description`">描述</Label>
                <Textarea :id="`${props.capability}-service-description`" v-model="serviceDescription" :maxlength="500" />
            </div>
            <div class="grid gap-2">
                <Label :for="`${props.capability}-api-key-name`">API Key 名称</Label>
                <Input :id="`${props.capability}-api-key-name`" v-model="apiKeyName" :maxlength="100" />
            </div>
            <div class="rounded-md border bg-muted/40 p-3 text-sm text-muted-foreground">
                创建服务时会同时生成第一个 API Key；之后可在服务详情中继续创建多个 Key。
            </div>
        </div>
        <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button variant="outline" :disabled="serviceCreating" @click="createServiceOpen = false">取消</Button>
            <Button :disabled="!serviceName.trim() || !apiKeyName.trim() || serviceCreating" @click="handleCreateService">
                <LoaderCircle v-if="serviceCreating" class="animate-spin" aria-hidden="true" />
                确认创建
            </Button>
        </div>
    </Dialog>

    <Sheet v-model="apiSheetOpen" class="flex w-full max-w-xl flex-col gap-6 overflow-y-auto p-6 sm:w-[36rem]">
        <div class="grid gap-2 pr-8">
            <p class="text-lg font-semibold text-foreground">服务详情</p>
            <p class="text-sm text-muted-foreground">查看服务配置、API Key 和{{ props.capabilityName }}调用示例。</p>
        </div>

        <div v-if="selectedServiceCall" class="grid gap-5">
            <div class="grid gap-1 rounded-md border bg-muted/40 p-4">
                <p class="truncate text-sm font-medium">{{ selectedServiceCall.name }}</p>
                <p class="text-xs text-muted-foreground">{{ selectedServiceCall.description || '暂无描述' }}</p>
                <code class="mt-2 truncate text-xs text-muted-foreground">服务 ID：{{ selectedServiceCall.id }}</code>
            </div>

            <div class="grid gap-2">
                <div class="flex items-center justify-between gap-3">
                    <Label>API Key</Label>
                    <Button size="sm" variant="outline" @click="createApiKeyOpen = true">
                        <Plus aria-hidden="true" />
                        创建 API Key
                    </Button>
                </div>
                <div class="grid gap-2">
                    <Button
                        v-for="apiKey in selectedServiceCall.apiKeys"
                        :key="apiKey.id"
                        :variant="selectedApiKey?.id === apiKey.id ? 'secondary' : 'outline'"
                        class="h-auto justify-between gap-3 p-3 text-left"
                        :aria-label="`查看 API Key ${apiKey.name}`"
                        @click="selectedApiKeyId = apiKey.id"
                    >
                        <span class="flex min-w-0 items-center gap-2">
                            <KeyRound class="size-4 shrink-0" aria-hidden="true" />
                            <span class="truncate">{{ apiKey.name }}</span>
                        </span>
                        <code class="max-w-36 truncate text-xs text-muted-foreground">{{ apiKey.key }}</code>
                    </Button>
                </div>
            </div>

            <div v-if="selectedApiKey" class="grid gap-5">
                <div class="grid gap-2">
                    <Label>当前 API Key</Label>
                    <div class="flex items-center gap-2 rounded-md border p-3">
                        <KeyRound class="size-4 text-muted-foreground" aria-hidden="true" />
                        <code class="min-w-0 flex-1 truncate text-sm">{{ selectedApiKey.key }}</code>
                        <Button variant="ghost" size="icon" aria-label="复制 API Key" @click="copyApiKey">
                            <Copy aria-hidden="true" />
                        </Button>
                    </div>
                </div>

                <div class="grid gap-2">
                    <Label>请求地址</Label>
                    <code class="overflow-x-auto rounded-md bg-muted p-3 text-sm">{{ endpoint }}</code>
                </div>

                <div class="grid gap-2">
                    <Label>请求示例</Label>
                    <pre class="overflow-x-auto rounded-md bg-muted p-3 text-sm leading-6 whitespace-pre-wrap">{{ curl }}</pre>
                </div>

                <p class="text-sm leading-6 text-muted-foreground">
                    {{
                        props.capability === 'knowledge_qa'
                            ? '响应类型为 text/event-stream，依次返回检索、思考、答案和统计事件。'
                            : '响应类型为 application/json，返回按相似度排序的知识库切片。'
                    }}
                </p>
            </div>
        </div>
    </Sheet>

    <Dialog v-model="createApiKeyOpen">
        <div class="flex flex-col gap-2 text-center sm:text-left">
            <p class="text-lg leading-none font-semibold">创建 API Key</p>
            <p class="text-sm text-muted-foreground">为「{{ selectedServiceCall?.name }}」创建一个新的调用凭证。</p>
        </div>
        <div class="grid gap-2">
            <Label :for="`${props.capability}-new-api-key-name`">API Key 名称</Label>
            <Input :id="`${props.capability}-new-api-key-name`" v-model="newApiKeyName" :maxlength="100" placeholder="例如：生产环境" />
        </div>
        <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button variant="outline" :disabled="apiKeyCreating" @click="createApiKeyOpen = false">取消</Button>
            <Button :disabled="!newApiKeyName.trim() || apiKeyCreating" @click="handleCreateApiKey">
                <LoaderCircle v-if="apiKeyCreating" class="animate-spin" aria-hidden="true" />
                确认创建
            </Button>
        </div>
    </Dialog>
</template>
