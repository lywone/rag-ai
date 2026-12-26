<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { KnowledgeBase } from '@yw-rag-ai/contracts'
import { FileText, Layers3, LoaderCircle } from 'lucide-vue-next'
import type { Component } from 'vue'
import { computed, provide, ref, watch } from 'vue'
import { RouterLink, RouterView, useRoute } from 'vue-router'

import WorkspacePage from '../components/workspace/WorkspacePage.vue'
import Button from '../components/ui/Button.vue'
import { cn } from '../lib/utils'
import type { KnowledgeBaseSection } from '../lib/types'
import { ApiRequestError } from '../services/api'
import { getKnowledgeBase } from '../services/knowledge-bases'
import { KNOWLEDGE_BASE_CONTEXT } from './knowledge-base-context'

const sections: Array<{ value: KnowledgeBaseSection; label: string; icon: Component }> = [
    { value: 'documents', label: '文档管理', icon: FileText },
    { value: 'chunks', label: '切片管理', icon: Layers3 },
]

const route = useRoute()
const knowledgeBaseId = computed(() => Number(route.params.knowledgeBaseId))
const hasValidKnowledgeBaseId = computed(() => Number.isInteger(knowledgeBaseId.value) && knowledgeBaseId.value > 0)

const knowledgeBase = ref<KnowledgeBase | null>(null)
const error = ref('')
const loading = ref(false)

const isUploadPage = computed(() => route.path.endsWith('/documents/upload'))
const activeSection = computed<KnowledgeBaseSection>(() => (route.path.endsWith('/chunks') ? 'chunks' : 'documents'))

provide(
    KNOWLEDGE_BASE_CONTEXT,
    computed(() => knowledgeBase.value as KnowledgeBase)
)

watch(
    knowledgeBaseId,
    async id => {
        if (!hasValidKnowledgeBaseId.value) {
            return
        }

        loading.value = true
        error.value = ''
        try {
            const response = await getKnowledgeBase(id)
            if (id === knowledgeBaseId.value) {
                knowledgeBase.value = response.data
            }
        } catch (requestError) {
            if (id === knowledgeBaseId.value) {
                knowledgeBase.value = null
                error.value = requestError instanceof ApiRequestError ? requestError.message : '知识库加载失败'
            }
        } finally {
            if (id === knowledgeBaseId.value) {
                loading.value = false
            }
        }
    },
    { immediate: true }
)

const retryLoad = () => {
    const id = knowledgeBaseId.value
    if (!hasValidKnowledgeBaseId.value) {
        return
    }

    loading.value = true
    error.value = ''
    void getKnowledgeBase(id)
        .then(response => {
            if (id === knowledgeBaseId.value) {
                knowledgeBase.value = response.data
            }
        })
        .catch(requestError => {
            if (id === knowledgeBaseId.value) {
                knowledgeBase.value = null
                error.value = requestError instanceof ApiRequestError ? requestError.message : '知识库加载失败'
            }
        })
        .finally(() => {
            if (id === knowledgeBaseId.value) {
                loading.value = false
            }
        })
}

const tabClass = (value: KnowledgeBaseSection) =>
    cn(
        'inline-flex h-7 items-center justify-center gap-2 whitespace-nowrap rounded-md px-3 text-sm font-medium transition-all [&_svg]:pointer-events-none [&_svg]:size-4 [&_svg]:shrink-0',
        activeSection.value === value ? 'bg-background text-foreground shadow-sm' : 'text-muted-foreground'
    )
</script>

<template>
    <WorkspacePage v-if="!hasValidKnowledgeBaseId || error" title="知识库">
        <div class="grid min-h-96 place-items-center gap-3 text-center">
            <p role="alert" class="text-sm text-destructive">
                {{ hasValidKnowledgeBaseId ? error : '知识库地址无效' }}
            </p>
            <div class="flex gap-3">
                <Button variant="outline" size="sm" @click="retryLoad">重新加载</Button>
                <Button variant="outline" size="sm" :as="RouterLink" to="/knowledge-bases">返回知识库</Button>
            </div>
        </div>
    </WorkspacePage>

    <WorkspacePage v-else-if="loading || !knowledgeBase || knowledgeBase.id !== knowledgeBaseId" title="知识库">
        <div class="flex min-h-96 items-center justify-center gap-2 text-sm text-muted-foreground">
            <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
            正在加载知识库
        </div>
    </WorkspacePage>

    <WorkspacePage v-else :content-class="isUploadPage ? 'overflow-hidden pb-0 sm:pb-0' : 'overflow-hidden'">
        <template #title>
            <nav aria-label="breadcrumb">
                <ol class="flex flex-wrap items-center gap-1.5 text-sm text-muted-foreground">
                    <template v-if="isUploadPage">
                        <li class="inline-flex min-w-0 items-center gap-1.5">
                            <RouterLink
                                :to="`/knowledge-bases/${knowledgeBase.id}/documents`"
                                class="transition-colors hover:text-foreground"
                            >
                                知识库详情
                            </RouterLink>
                        </li>
                        <li role="presentation" aria-hidden="true" class="text-muted-foreground/60">/</li>
                        <li class="inline-flex min-w-0 items-center gap-1.5">
                            <span role="link" aria-disabled="true" aria-current="page" class="truncate font-medium text-foreground">
                                导入数据
                            </span>
                        </li>
                    </template>
                    <template v-else>
                        <li class="inline-flex min-w-0 items-center gap-1.5">
                            <RouterLink to="/knowledge-bases" class="transition-colors hover:text-foreground">知识库</RouterLink>
                        </li>
                        <li role="presentation" aria-hidden="true" class="text-muted-foreground/60">/</li>
                        <li class="inline-flex min-w-0 items-center gap-1.5">
                            <span role="link" aria-disabled="true" aria-current="page" class="truncate font-medium text-foreground">
                                {{ knowledgeBase.name }}
                            </span>
                        </li>
                    </template>
                </ol>
            </nav>
        </template>

        <div :class="isUploadPage ? 'flex h-full min-h-0 flex-col' : 'flex h-full min-h-0 flex-col gap-6'">
            <div
                v-if="!isUploadPage"
                class="inline-flex h-9 shrink-0 items-center justify-center self-start rounded-lg bg-muted p-1 text-muted-foreground"
                role="tablist"
                aria-label="知识库内容"
            >
                <RouterLink
                    v-for="section in sections"
                    :key="section.value"
                    :to="`/knowledge-bases/${knowledgeBase.id}/${section.value}`"
                    role="tab"
                    :aria-selected="activeSection === section.value"
                    :class="tabClass(section.value)"
                >
                    <component :is="section.icon" aria-hidden="true" />
                    {{ section.label }}
                </RouterLink>
            </div>
            <div class="min-h-0 flex-1">
                <RouterView v-slot="{ Component }">
                    <component :is="Component" :key="knowledgeBase.id" />
                </RouterView>
            </div>
        </div>
    </WorkspacePage>
</template>
