<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { RetrievalResult, ServiceCallConfig } from '@yw-rag-ai/contracts'
import { Bot, History, LoaderCircle, Search } from 'lucide-vue-next'
import { computed, ref } from 'vue'

import Badge from '../../components/ui/Badge.vue'
import Button from '../../components/ui/Button.vue'
import Card from '../../components/ui/Card.vue'
import Input from '../../components/ui/Input.vue'
import Label from '../../components/ui/Label.vue'
import Separator from '../../components/ui/Separator.vue'
import ApiServicePanel from '../../components/workspace/ApiServicePanel.vue'
import KnowledgeBaseSelector from '../../components/workspace/KnowledgeBaseSelector.vue'
import RetrievalSettingsPanel from '../../components/workspace/RetrievalSettingsPanel.vue'
import WorkspacePage from '../../components/workspace/WorkspacePage.vue'
import { useKnowledgeBaseSelection } from '../../composables/use-knowledge-base-selection'
import { RERANK_MODELS } from '../../components/workspace/retrieval-models'
import type { SelectedKnowledgeBase } from '../../lib/types'
import { ApiRequestError } from '../../services/api'
import { searchKnowledgeBases } from '../../services/retrieval'
import { useToastStore } from '../../stores/toast'

const sampleQuery = 'lyy 成绩是多少？'
const getErrorMessage = (error: unknown) => (error instanceof ApiRequestError ? error.message : '请求失败，请稍后重试')

const toastStore = useToastStore()
const {
    knowledgeBases,
    selectedKnowledgeBases,
    knowledgeBasesLoading,
    knowledgeBasesError,
    updateSelectedKnowledgeBases,
    reloadKnowledgeBases,
} = useKnowledgeBaseSelection('retrieval')

const query = ref('')
const topK = ref(10)
const minScore = ref(0)
const rerank = ref(false)
const rerankModel = ref<string>(RERANK_MODELS[0].value)
const results = ref<RetrievalResult[]>([])
const hasSearched = ref(false)
const searching = ref(false)
const searchError = ref('')

const serviceConfig = computed<ServiceCallConfig>(() => ({
    knowledgeBases: selectedKnowledgeBases.value.map(item => ({
        knowledgeBaseId: item.knowledgeBase.id,
        weight: item.weight,
    })),
    topK: topK.value,
    minScore: minScore.value,
    denseWeight: 0.5,
    rerank: rerank.value,
    ...(rerank.value ? { rerankModel: rerankModel.value } : {}),
}))

const handleKnowledgeBasesChange = (selected: SelectedKnowledgeBase[]) => {
    updateSelectedKnowledgeBases(selected)
    hasSearched.value = false
    results.value = []
    searchError.value = ''
}

const handleSearch = async () => {
    const normalizedQuery = query.value.trim()
    if (!normalizedQuery || selectedKnowledgeBases.value.length === 0) {
        return
    }

    searching.value = true
    hasSearched.value = true
    searchError.value = ''
    try {
        const response = await searchKnowledgeBases({
            query: normalizedQuery,
            knowledgeBases: selectedKnowledgeBases.value.map(item => ({
                knowledgeBaseId: item.knowledgeBase.id,
                weight: item.weight,
            })),
            topK: topK.value,
            minScore: minScore.value,
            denseWeight: 0.5,
            rerank: rerank.value,
            ...(rerank.value ? { rerankModel: rerankModel.value } : {}),
        })
        results.value = response.data.results
        toastStore.toast({
            variant: 'success',
            title: '检索完成',
            description: `返回 ${response.data.results.length} 条命中结果`,
        })
    } catch (error) {
        results.value = []
        searchError.value = getErrorMessage(error)
    } finally {
        searching.value = false
    }
}
</script>

<template>
    <WorkspacePage title="检索调试" content-class="p-0 sm:p-0">
        <div class="grid min-h-[calc(100dvh-4rem)] gap-0 lg:h-[calc(100dvh-4rem)] lg:min-h-0 lg:grid-cols-[26rem_auto_minmax(0,1fr)]">
            <aside class="grid content-start gap-3 p-4 sm:p-6 lg:min-h-0 lg:overflow-y-auto lg:py-6 lg:pr-4 lg:pl-6">
                <KnowledgeBaseSelector
                    :knowledge-bases="knowledgeBases"
                    :selected="selectedKnowledgeBases"
                    :loading="knowledgeBasesLoading"
                    :error="knowledgeBasesError"
                    @change="handleKnowledgeBasesChange"
                    @retry="reloadKnowledgeBases"
                />

                <RetrievalSettingsPanel
                    v-model:top-k="topK"
                    v-model:min-score="minScore"
                    v-model:rerank="rerank"
                    v-model:rerank-model="rerankModel"
                />

                <ApiServicePanel
                    capability="retrieval"
                    capability-name="检索"
                    default-service-name="知识检索服务"
                    default-service-description="提供多知识库检索能力"
                    :config="serviceConfig"
                    :sample-query="sampleQuery"
                    :disabled="selectedKnowledgeBases.length === 0"
                />
            </aside>

            <Separator class="lg:hidden" />
            <Separator orientation="vertical" class="hidden lg:block" />

            <section class="relative flex min-h-[42rem] min-w-0 flex-col overflow-hidden bg-muted/40 lg:h-full lg:min-h-0">
                <form class="shrink-0 px-4 pt-4 sm:px-6 sm:pt-6" @submit.prevent="handleSearch">
                    <div class="mx-auto grid w-full max-w-3xl gap-2">
                        <div class="flex justify-end">
                            <Button variant="ghost" size="sm" @click="query = sampleQuery">
                                <History aria-hidden="true" />
                                检索历史
                            </Button>
                        </div>
                        <div class="flex gap-2 rounded-lg border bg-card p-3 shadow-sm">
                            <Label class="sr-only" for="retrieval-query">检索内容</Label>
                            <Input
                                id="retrieval-query"
                                v-model="query"
                                :maxlength="1500"
                                placeholder="请输入要检索的内容"
                                class="border-0 shadow-none focus-visible:ring-0"
                            />
                            <Button
                                type="submit"
                                size="icon"
                                :disabled="!query.trim() || selectedKnowledgeBases.length === 0 || searching"
                                aria-label="检索"
                            >
                                <LoaderCircle v-if="searching" class="animate-spin" aria-hidden="true" />
                                <Search v-else aria-hidden="true" />
                            </Button>
                        </div>
                        <p
                            v-if="selectedKnowledgeBases.length === 0 && !knowledgeBasesLoading"
                            class="text-center text-xs text-muted-foreground"
                        >
                            请先在左侧添加参与检索的知识库
                        </p>
                    </div>
                </form>

                <div class="min-h-0 flex-1 overflow-y-auto overscroll-contain p-4 pt-6 sm:p-6 sm:pt-6">
                    <div v-if="!hasSearched" class="grid h-full min-h-80 place-items-center text-center">
                        <div class="grid max-w-sm place-items-center gap-3">
                            <div class="grid size-12 place-items-center rounded-full border bg-background text-muted-foreground shadow-sm">
                                <Bot class="size-6" aria-hidden="true" />
                            </div>
                            <div>
                                <p class="text-sm font-medium">暂无检索结果</p>
                                <p class="mt-1 text-sm text-muted-foreground">添加知识库并输入检索内容后开始调试</p>
                            </div>
                        </div>
                    </div>

                    <div v-else-if="searching" class="flex h-full min-h-80 items-center justify-center gap-2 text-sm text-muted-foreground">
                        <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                        正在检索知识库
                    </div>

                    <div v-else-if="searchError" class="grid h-full min-h-80 place-items-center text-center">
                        <div class="grid gap-3">
                            <p role="alert" class="text-sm text-destructive">{{ searchError }}</p>
                            <Button variant="outline" size="sm" @click="handleSearch">重新检索</Button>
                        </div>
                    </div>

                    <div v-else-if="results.length === 0" class="grid h-full min-h-80 place-items-center text-center">
                        <div>
                            <p class="text-sm font-medium">未命中相关内容</p>
                            <p class="mt-1 text-sm text-muted-foreground">可以尝试调整查询内容、结果数量或最低相似度</p>
                        </div>
                    </div>

                    <div v-else class="mx-auto grid w-full max-w-3xl gap-3">
                        <Card v-for="result in results" :key="result.chunkId" class="gap-4 py-5 shadow-none">
                            <div class="grid gap-3 px-5 sm:grid-cols-[auto_minmax(0,1fr)_auto] sm:items-center">
                                <Badge variant="secondary">相似度 {{ result.score.toFixed(2) }}</Badge>
                                <div class="min-w-0">
                                    <div class="truncate text-sm leading-none font-semibold">{{ result.sourceName }}</div>
                                    <p class="mt-1 truncate text-sm text-muted-foreground">切片 ID：{{ result.chunkId }}</p>
                                </div>
                                <Badge variant="outline" class="max-w-full truncate">{{ result.knowledgeBaseName }}</Badge>
                            </div>
                            <div class="px-5">
                                <div class="rounded-md bg-muted p-4 text-sm leading-6 break-words whitespace-pre-wrap">
                                    {{ result.content }}
                                </div>
                            </div>
                        </Card>
                    </div>
                </div>
            </section>
        </div>
    </WorkspacePage>
</template>
