<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { ServiceCallConfig } from '@yw-rag-ai/contracts'
import { Bot, SendHorizontal } from 'lucide-vue-next'
import { computed, ref } from 'vue'

import Button from '../../components/ui/Button.vue'
import Card from '../../components/ui/Card.vue'
import Separator from '../../components/ui/Separator.vue'
import Textarea from '../../components/ui/Textarea.vue'
import ApiServicePanel from '../../components/workspace/ApiServicePanel.vue'
import KnowledgeBaseSelector from '../../components/workspace/KnowledgeBaseSelector.vue'
import RetrievalSettingsPanel from '../../components/workspace/RetrievalSettingsPanel.vue'
import WorkspacePage from '../../components/workspace/WorkspacePage.vue'
import { useKnowledgeBaseSelection } from '../../composables/use-knowledge-base-selection'
import { RERANK_MODELS } from '../../components/workspace/retrieval-models'
import type { SelectedKnowledgeBase } from '../../lib/types'
import { ApiRequestError } from '../../services/api'
import { streamKnowledgeBase } from '../../services/knowledge-qa'
import AssistantMessage from './AssistantMessage.vue'
import type { ChatMessage } from './chat-types'

const getErrorMessage = (error: unknown) => (error instanceof ApiRequestError ? error.message : '请求失败，请稍后重试')
const stripTrailingSourceCitation = (text: string) => text.replace(/\s*\[(?:资料\s*\d+(?:\s*[,，]\s*资料\s*\d+)*)\]\s*$/u, '')

const {
    knowledgeBases,
    selectedKnowledgeBases,
    knowledgeBasesLoading,
    knowledgeBasesError,
    updateSelectedKnowledgeBases,
    reloadKnowledgeBases,
} = useKnowledgeBaseSelection('knowledge-qa')

const topK = ref(10)
const minScore = ref(0)
const rerank = ref(false)
const rerankModel = ref<string>(RERANK_MODELS[0].value)
const query = ref('')
const messages = ref<ChatMessage[]>([])
const loading = ref(false)
const error = ref('')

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
    error.value = ''
}

const handleQueryKeyDown = (event: KeyboardEvent) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
        event.preventDefault()
        ;(event.target as HTMLTextAreaElement).form?.requestSubmit()
    }
}

const handleSubmit = async () => {
    const question = query.value.trim()

    if (!question || selectedKnowledgeBases.value.length === 0 || loading.value) {
        return
    }

    const messageId = Date.now()
    const assistantMessageId = messageId + 1
    messages.value = [
        ...messages.value,
        { id: messageId, role: 'user', content: question },
        {
            id: assistantMessageId,
            role: 'assistant',
            content: '',
            query: question,
            sources: [],
            thinking: '',
            stage: 'retrieving',
            retrievalCompleted: false,
        },
    ]
    query.value = ''
    error.value = ''
    loading.value = true

    try {
        await streamKnowledgeBase(
            {
                query: question,
                knowledgeBases: selectedKnowledgeBases.value.map(item => ({
                    knowledgeBaseId: item.knowledgeBase.id,
                    weight: item.weight,
                })),
                topK: topK.value,
                minScore: minScore.value,
                denseWeight: 0.5,
                rerank: rerank.value,
                ...(rerank.value ? { rerankModel: rerankModel.value } : {}),
            },
            streamEvent => {
                if (streamEvent.type === 'error') {
                    error.value = streamEvent.message
                }

                messages.value = messages.value.map(message => {
                    if (message.id !== assistantMessageId) {
                        return message
                    }

                    if (streamEvent.type === 'retrieval') {
                        return {
                            ...message,
                            query: streamEvent.query,
                            sources: streamEvent.sources,
                            stage: 'reasoning',
                            retrievalCompleted: true,
                        }
                    }

                    if (streamEvent.type === 'reasoning_delta') {
                        return {
                            ...message,
                            thinking: `${message.thinking ?? ''}${streamEvent.content}`,
                            stage: 'reasoning',
                        }
                    }

                    if (streamEvent.type === 'answer_delta') {
                        return {
                            ...message,
                            content: stripTrailingSourceCitation(`${message.content}${streamEvent.content}`),
                            stage: 'answering',
                        }
                    }

                    if (streamEvent.type === 'done') {
                        return { ...message, stage: 'done', stats: streamEvent.stats }
                    }

                    return { ...message, content: streamEvent.message, stage: 'error' }
                })
            }
        )
    } catch (requestError) {
        const message = getErrorMessage(requestError)
        error.value = message
        messages.value = messages.value.map(item => (item.id === assistantMessageId ? { ...item, content: message, stage: 'error' } : item))
    } finally {
        loading.value = false
    }
}
</script>

<template>
    <WorkspacePage title="知识问答" content-class="p-0 sm:p-0">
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
                    capability="knowledge_qa"
                    capability-name="问答"
                    default-service-name="知识问答服务"
                    default-service-description="提供知识库问答能力"
                    :config="serviceConfig"
                    sample-query="lyy 的成绩是多少？"
                    :disabled="selectedKnowledgeBases.length === 0"
                />
            </aside>

            <Separator class="lg:hidden" />
            <Separator orientation="vertical" class="hidden lg:block" />

            <section class="flex min-h-[42rem] min-w-0 flex-col overflow-hidden bg-muted/40 lg:h-full lg:min-h-0">
                <div class="min-h-0 flex-1 overflow-y-auto p-4 sm:p-6">
                    <div class="mx-auto flex w-full max-w-3xl flex-col gap-5">
                        <div v-if="messages.length === 0" class="grid min-h-80 flex-1 place-items-center text-center">
                            <div class="grid max-w-sm place-items-center gap-3">
                                <div
                                    class="grid size-12 place-items-center rounded-full border bg-background text-muted-foreground shadow-sm"
                                >
                                    <Bot class="size-6" aria-hidden="true" />
                                </div>
                                <div>
                                    <p class="text-sm font-medium">开始知识问答</p>
                                    <p class="mt-1 text-sm text-muted-foreground">添加知识库并输入问题后开始对话</p>
                                </div>
                            </div>
                        </div>

                        <template v-else>
                            <template v-for="message in messages" :key="message.id">
                                <AssistantMessage v-if="message.role === 'assistant'" :message="message" />
                                <div v-else class="flex justify-end">
                                    <Card
                                        class="max-w-[85%] gap-0 rounded-lg border-primary bg-primary px-4 py-3 text-primary-foreground shadow-none"
                                    >
                                        <p class="text-sm leading-6 whitespace-pre-wrap">{{ message.content }}</p>
                                    </Card>
                                </div>
                            </template>
                        </template>
                    </div>
                </div>

                <form class="shrink-0 px-4 pb-4 sm:px-6 sm:pb-6" @submit.prevent="handleSubmit">
                    <div class="mx-auto grid w-full max-w-3xl gap-2 rounded-lg border bg-card p-3 shadow-sm">
                        <label class="sr-only" for="qa-query">提问内容</label>
                        <Textarea
                            id="qa-query"
                            v-model="query"
                            :maxlength="1500"
                            placeholder="请输入你的问题"
                            :disabled="loading"
                            class="min-h-24 resize-none border-0 p-1 shadow-none focus-visible:ring-0"
                            @keydown="handleQueryKeyDown"
                        />
                        <div class="flex items-center justify-between gap-3">
                            <div class="flex min-w-0 items-center gap-2">
                                <span class="text-xs text-muted-foreground">{{ query.length }}/1500</span>
                                <span v-if="error" role="alert" class="truncate text-xs text-destructive">{{ error }}</span>
                            </div>
                            <Button
                                type="submit"
                                size="icon"
                                :disabled="!query.trim() || selectedKnowledgeBases.length === 0 || loading"
                                aria-label="发送问题"
                            >
                                <SendHorizontal aria-hidden="true" />
                            </Button>
                        </div>
                    </div>
                </form>
            </section>
        </div>
    </WorkspacePage>
</template>
