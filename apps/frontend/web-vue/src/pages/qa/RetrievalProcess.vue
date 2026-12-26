<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { RetrievalResult } from '@yw-rag-ai/contracts'
import { ChevronDown, ChevronUp, Database, FileText, LoaderCircle } from 'lucide-vue-next'
import { ref } from 'vue'

import ProcessPanel from './ProcessPanel.vue'

const props = defineProps<{
    query: string
    sources: RetrievalResult[]
    state: 'loading' | 'done' | 'error'
}>()

const expandedSourceIds = ref<Set<number>>(new Set())

const toggleSource = (chunkId: number) => {
    const next = new Set(expandedSourceIds.value)
    if (next.has(chunkId)) {
        next.delete(chunkId)
    } else {
        next.add(chunkId)
    }
    expandedSourceIds.value = next
}
</script>

<template>
    <ProcessPanel :key="props.state" :icon="Database" title="知识库搜索" :default-open="props.state === 'loading'">
        <template #summary>
            <span v-if="props.state === 'loading'" class="flex items-center gap-1.5">
                <LoaderCircle class="size-3.5 animate-spin" aria-hidden="true" />
                正在检索
            </span>
            <span v-else-if="props.state === 'error'" class="text-destructive">检索失败</span>
            <span v-else>命中 {{ props.sources.length }} 条</span>
        </template>

        <div class="grid gap-3">
            <p class="text-sm leading-6 text-muted-foreground">{{ props.query }}</p>

            <div v-if="props.state === 'loading'" class="flex items-center gap-2 py-2 text-sm text-muted-foreground">
                <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                正在匹配相关知识库切片
            </div>

            <p v-else-if="props.state === 'error'" class="py-2 text-sm text-destructive">知识库检索未完成</p>

            <div v-else class="grid gap-2">
                <p class="text-sm font-medium">检索结果（{{ props.sources.length }}）</p>
                <div v-if="props.sources.length === 0" class="rounded-md bg-background/50 px-3 py-4 text-sm text-muted-foreground">
                    未命中相关资料
                </div>
                <template v-else>
                    <div v-for="source in props.sources" :key="source.chunkId" class="overflow-hidden rounded-md bg-background/50">
                        <button
                            type="button"
                            class="flex w-full min-w-0 items-center gap-3 px-3 py-2.5 text-left text-sm transition-colors hover:bg-muted/60"
                            :aria-expanded="expandedSourceIds.has(source.chunkId)"
                            :aria-label="`${expandedSourceIds.has(source.chunkId) ? '收起' : '展开'}${source.sourceName}`"
                            @click="toggleSource(source.chunkId)"
                        >
                            <FileText class="size-4 shrink-0 text-muted-foreground" aria-hidden="true" />
                            <span class="min-w-0 flex-1 truncate">{{ source.sourceName }}</span>
                            <span class="shrink-0 text-xs text-muted-foreground">
                                得分 <span class="font-medium text-primary">{{ source.score.toFixed(2) }}</span>
                            </span>
                            <ChevronUp
                                v-if="expandedSourceIds.has(source.chunkId)"
                                class="size-4 shrink-0 text-muted-foreground"
                                aria-hidden="true"
                            />
                            <ChevronDown v-else class="size-4 shrink-0 text-muted-foreground" aria-hidden="true" />
                        </button>
                        <div v-if="expandedSourceIds.has(source.chunkId)" class="bg-muted/40 px-3 py-3">
                            <p class="text-sm leading-6 break-words whitespace-pre-wrap text-muted-foreground">{{ source.content }}</p>
                        </div>
                    </div>
                </template>
            </div>
        </div>
    </ProcessPanel>
</template>
