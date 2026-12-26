<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { Brain, LoaderCircle } from 'lucide-vue-next'
import { computed } from 'vue'

import Badge from '../../components/ui/Badge.vue'
import ProcessPanel from './ProcessPanel.vue'
import RetrievalProcess from './RetrievalProcess.vue'
import type { ChatMessage } from './chat-types'

const props = defineProps<{ message: ChatMessage }>()

const sources = computed(() => props.message.sources ?? [])
const stage = computed(() => props.message.stage ?? 'done')
const retrievalState = computed<'loading' | 'done' | 'error'>(() =>
    stage.value === 'retrieving' ? 'loading' : props.message.retrievalCompleted ? 'done' : 'error'
)
const reasoning = computed(() => props.message.thinking ?? '')
const reasoningActive = computed(() => stage.value === 'reasoning')
const answerVisible = computed(() => stage.value === 'answering' || stage.value === 'done' || stage.value === 'error')

const formatDuration = (durationMs: number) => (durationMs >= 1000 ? `${(durationMs / 1000).toFixed(2)}s` : `${durationMs}ms`)
</script>

<template>
    <div class="flex items-start">
        <div class="grid w-full min-w-0 gap-3">
            <RetrievalProcess :query="props.message.query ?? ''" :sources="sources" :state="retrievalState" />

            <ProcessPanel
                v-if="props.message.retrievalCompleted"
                :key="reasoningActive ? 'reasoning' : 'complete'"
                :icon="Brain"
                title="深度思考"
                :default-open="reasoningActive"
            >
                <template #summary>
                    <span v-if="reasoningActive" class="flex items-center gap-1.5">
                        <LoaderCircle class="size-3.5 animate-spin" aria-hidden="true" />
                        正在思考
                    </span>
                    <span v-else-if="stage === 'error'" class="text-destructive">思考中断</span>
                    <span v-else>已完成</span>
                </template>

                <p v-if="reasoning" class="text-sm leading-6 whitespace-pre-wrap text-muted-foreground">{{ reasoning }}</p>
                <div v-else-if="reasoningActive" class="flex items-center gap-2 text-sm text-muted-foreground">
                    <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                    等待模型返回思考内容
                </div>
                <p v-else class="text-sm text-muted-foreground">模型未返回深度思考内容</p>
            </ProcessPanel>

            <div v-if="answerVisible" class="grid gap-3 px-1">
                <div v-if="stage === 'answering' && !props.message.content" class="flex items-center gap-2 text-sm text-muted-foreground">
                    <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                    正在生成答案
                </div>
                <p v-else class="text-sm leading-7 whitespace-pre-wrap" :class="stage === 'error' ? 'text-destructive' : ''">
                    {{ props.message.content }}
                </p>

                <div v-if="stage !== 'error'" class="flex items-center gap-2 text-xs text-muted-foreground">
                    <span>回答基于 {{ sources.length }} 条知识库资料生成</span>
                    <Badge v-if="sources.length > 0" variant="secondary">可追溯</Badge>
                </div>

                <div
                    v-if="stage === 'done' && props.message.stats"
                    class="flex flex-wrap items-center justify-end gap-x-3 gap-y-1 pt-1 text-xs text-muted-foreground"
                >
                    <span>耗时：{{ formatDuration(props.message.stats.durationMs) }}</span>
                    <span class="border-l pl-3">输入 Tokens：{{ props.message.stats.inputTokens ?? '--' }}</span>
                    <span class="border-l pl-3">输出 Tokens：{{ props.message.stats.outputTokens ?? '--' }}</span>
                </div>
            </div>
        </div>
    </div>
</template>
