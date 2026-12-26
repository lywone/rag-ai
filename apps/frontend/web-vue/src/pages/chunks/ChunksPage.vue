<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { ChunkItem, DocumentItem } from '@yw-rag-ai/contracts'
import { AlertCircle, FileText, LoaderCircle, Search, Trash2 } from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import Button from '../../components/ui/Button.vue'
import Dialog from '../../components/ui/Dialog.vue'
import Input from '../../components/ui/Input.vue'
import Select from '../../components/ui/Select.vue'
import Switch from '../../components/ui/Switch.vue'
import { useKnowledgeBaseContext } from '../../layouts/knowledge-base-context'
import { ApiRequestError } from '../../services/api'
import { deleteChunk, listChunks, listDocuments, updateChunkEnabled } from '../../services/documents'
import { useToastStore } from '../../stores/toast'

const formatDateTime = (value: string) =>
    new Intl.DateTimeFormat('zh-CN', {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
        hour: '2-digit',
        minute: '2-digit',
        hour12: false,
    }).format(new Date(value))

const knowledgeBase = useKnowledgeBaseContext()
const route = useRoute()
const router = useRouter()
const toastStore = useToastStore()

const chunks = ref<ChunkItem[]>([])
const documents = ref<DocumentItem[]>([])
const loading = ref(true)
const error = ref('')
const keyword = ref('')
const deleteTarget = ref<ChunkItem | null>(null)
const deleting = ref(false)
const updatingChunkId = ref<number | null>(null)

let active = true

const documentId = computed(() => (typeof route.query.documentId === 'string' ? route.query.documentId : 'all'))

const loadData = async () => {
    try {
        const [chunkResponse, documentResponse] = await Promise.all([
            listChunks(knowledgeBase.value.id),
            listDocuments(knowledgeBase.value.id),
        ])
        if (active) {
            chunks.value = chunkResponse.data
            documents.value = documentResponse.data
            error.value = ''
        }
    } catch (requestError) {
        if (active) {
            error.value = requestError instanceof ApiRequestError ? requestError.message : '切片列表加载失败'
        }
    } finally {
        if (active) {
            loading.value = false
        }
    }
}

onMounted(() => {
    void loadData()
})

onBeforeUnmount(() => {
    active = false
})

const documentOptions = computed(() => {
    const sorted = [...documents.value].sort((left, right) => left.name.localeCompare(right.name, 'zh-CN'))
    return [{ value: 'all', label: '全部文档' }, ...sorted.map(document => ({ value: String(document.id), label: document.name }))]
})

const filteredChunks = computed(() => {
    const normalizedKeyword = keyword.value.trim().toLowerCase()

    return chunks.value.filter(
        chunk =>
            (documentId.value === 'all' || chunk.documentId === Number(documentId.value)) &&
            (!normalizedKeyword || String(chunk.id).includes(normalizedKeyword))
    )
})

const handleDocumentChange = (value: string) => {
    void router.replace({
        query: value === 'all' ? {} : { documentId: value },
    })
}

const handleDelete = async () => {
    if (!deleteTarget.value) {
        return
    }

    const target = deleteTarget.value
    deleting.value = true
    try {
        await deleteChunk(knowledgeBase.value.id, target.id)
        chunks.value = chunks.value.filter(chunk => chunk.id !== target.id)
        toastStore.toast({ variant: 'success', title: '切片已删除', description: `切片 #${target.chunkNo + 1} 已从列表中移除。` })
        deleteTarget.value = null
    } catch (requestError) {
        toastStore.toast({
            variant: 'destructive',
            title: '删除失败',
            description: requestError instanceof ApiRequestError ? requestError.message : '切片删除失败',
        })
    } finally {
        deleting.value = false
    }
}

const handleEnabledChange = async (chunk: ChunkItem, enabled: boolean) => {
    updatingChunkId.value = chunk.id
    try {
        const response = await updateChunkEnabled(knowledgeBase.value.id, chunk.id, enabled)
        chunks.value = chunks.value.map(item => (item.id === response.data.id ? response.data : item))
    } catch (requestError) {
        toastStore.toast({
            variant: 'destructive',
            title: '更新失败',
            description: requestError instanceof ApiRequestError ? requestError.message : '切片启用状态更新失败',
        })
    } finally {
        updatingChunkId.value = null
    }
}
</script>

<template>
    <div class="flex h-full min-h-0 min-w-0 flex-col gap-6">
        <div class="flex shrink-0 flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
            <span class="text-sm text-muted-foreground">共 {{ filteredChunks.length }} 个切片</span>

            <div class="grid w-full gap-2 sm:grid-cols-2 xl:w-auto xl:grid-cols-[14rem_16rem]">
                <Select
                    aria-label="筛选文档"
                    class="min-w-0"
                    :options="documentOptions"
                    :model-value="documentId"
                    @update:model-value="handleDocumentChange"
                />

                <div class="relative min-w-0">
                    <Search class="pointer-events-none absolute top-1/2 left-3 -translate-y-1/2 text-muted-foreground" aria-hidden="true" />
                    <Input v-model="keyword" class="pl-9" aria-label="搜索切片 ID" placeholder="搜索切片 ID" />
                </div>
            </div>
        </div>

        <div v-if="loading" class="flex min-h-0 flex-1 items-center justify-center gap-2 rounded-lg border text-sm text-muted-foreground">
            <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
            正在加载切片
        </div>

        <div v-else-if="error" class="flex min-h-0 flex-1 items-center justify-center gap-2 rounded-lg border text-sm text-destructive">
            <AlertCircle class="size-4" aria-hidden="true" />
            {{ error }}
        </div>

        <div
            v-else-if="filteredChunks.length === 0"
            class="grid min-h-0 flex-1 place-items-center rounded-lg border text-sm text-muted-foreground"
        >
            未找到匹配的切片
        </div>

        <div v-else role="list" aria-label="切片列表" class="min-h-0 min-w-0 flex-1 overflow-y-auto rounded-lg border bg-background">
            <article
                v-for="chunk in filteredChunks"
                :key="chunk.id"
                role="listitem"
                class="group grid min-w-0 gap-3 border-b p-3 last:border-b-0 sm:p-4"
            >
                <div class="flex min-w-0 flex-col gap-2 sm:flex-row sm:items-start sm:justify-between">
                    <div class="flex min-w-0 flex-wrap items-center gap-2.5 text-xs">
                        <span class="font-medium">{{ chunk.chunkNo + 1 }}</span>
                        <span class="h-3 w-px bg-border" aria-hidden="true" />
                        <span class="text-muted-foreground">{{ chunk.charCount }} 个字符</span>
                    </div>
                    <div
                        class="flex shrink-0 items-center gap-2 rounded-md border bg-background p-0.5 opacity-100 shadow-sm transition-opacity sm:pointer-events-none sm:opacity-0 sm:group-hover:pointer-events-auto sm:group-hover:opacity-100 sm:group-focus-within:pointer-events-auto sm:group-focus-within:opacity-100"
                    >
                        <label class="flex items-center px-1.5">
                            <Switch
                                :model-value="chunk.enabled"
                                :disabled="updatingChunkId === chunk.id"
                                :aria-label="`启用切片 ${chunk.id}`"
                                @update:model-value="enabled => handleEnabledChange(chunk, enabled)"
                            />
                        </label>
                        <Button
                            variant="ghost"
                            size="sm"
                            class="h-7 gap-1 px-2 text-destructive hover:text-destructive [&_svg]:size-3.5"
                            :aria-label="`删除切片 ${chunk.id}`"
                            @click="deleteTarget = chunk"
                        >
                            <Trash2 aria-hidden="true" />
                            删除
                        </Button>
                    </div>
                </div>

                <p class="min-w-0 text-xs leading-5 break-all whitespace-pre-wrap text-foreground">{{ chunk.content }}</p>

                <div class="flex min-w-0 flex-wrap items-center gap-x-4 gap-y-2 text-xs text-muted-foreground">
                    <span class="inline-flex min-w-0 items-center gap-1.5 break-all">
                        <FileText class="size-3.5 shrink-0" aria-hidden="true" />
                        {{ chunk.sourceName }}
                    </span>
                    <span>文档 ID {{ chunk.documentId }}</span>
                    <span>切片 ID {{ chunk.id }}</span>
                    <span>更新于 {{ formatDateTime(chunk.updatedAt) }}</span>
                </div>
            </article>
        </div>

        <Dialog :model-value="Boolean(deleteTarget)" @update:model-value="value => !value && !deleting && (deleteTarget = null)">
            <div class="flex flex-col gap-2 text-center sm:text-left">
                <p class="text-lg leading-none font-semibold">删除切片</p>
                <p class="text-sm text-muted-foreground">确定删除切片 #{{ (deleteTarget?.chunkNo ?? 0) + 1 }} 吗？该操作无法撤销。</p>
            </div>
            <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
                <Button variant="outline" :disabled="deleting" @click="deleteTarget = null">取消</Button>
                <Button variant="destructive" :disabled="deleting" @click="handleDelete">
                    <LoaderCircle v-if="deleting" class="animate-spin" aria-hidden="true" />
                    确认删除
                </Button>
            </div>
        </Dialog>
    </div>
</template>
