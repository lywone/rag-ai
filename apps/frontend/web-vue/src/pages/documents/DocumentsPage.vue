<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { DocumentItem } from '@yw-rag-ai/contracts'
import { AlertCircle, CheckCircle2, Clock3, FileSpreadsheet, LoaderCircle, Search, Trash2, Upload } from 'lucide-vue-next'
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import Badge from '../../components/ui/Badge.vue'
import Button from '../../components/ui/Button.vue'
import Card from '../../components/ui/Card.vue'
import Dialog from '../../components/ui/Dialog.vue'
import Input from '../../components/ui/Input.vue'
import { useKnowledgeBaseContext } from '../../layouts/knowledge-base-context'
import { ApiRequestError } from '../../services/api'
import { deleteDocument, listDocuments } from '../../services/documents'
import { useToastStore } from '../../stores/toast'
import { formatLocalDateTime, getStrategyLabel } from './document-model'

const statusLabels: Record<DocumentItem['status'], string> = {
    pending: '等待处理',
    processing: '处理中',
    chunked: '切分完成',
    embedding: '向量化中',
    completed: '处理完成',
    failed: '处理失败',
}

const knowledgeBase = useKnowledgeBaseContext()
const toastStore = useToastStore()

const documents = ref<DocumentItem[]>([])
const loading = ref(true)
const error = ref('')
const keyword = ref('')
const deleteTarget = ref<DocumentItem | null>(null)
const deleting = ref(false)

let active = true

const loadDocuments = async () => {
    try {
        const response = await listDocuments(knowledgeBase.value.id)
        if (active) {
            documents.value = response.data
            error.value = ''
        }
    } catch (requestError) {
        if (active) {
            error.value = requestError instanceof ApiRequestError ? requestError.message : '文档列表加载失败'
        }
    } finally {
        if (active) {
            loading.value = false
        }
    }
}

onMounted(() => {
    void loadDocuments()
})

onBeforeUnmount(() => {
    active = false
})

const filteredDocuments = computed(() => {
    const normalizedKeyword = keyword.value.trim().toLocaleLowerCase()
    return documents.value.filter(document => document.name.toLocaleLowerCase().includes(normalizedKeyword))
})

const handleDelete = async () => {
    if (!deleteTarget.value) {
        return
    }

    const target = deleteTarget.value
    deleting.value = true
    try {
        await deleteDocument(knowledgeBase.value.id, target.id)
        documents.value = documents.value.filter(document => document.id !== target.id)
        toastStore.toast({ variant: 'success', title: '文档已删除', description: `${target.name} 及其切片已移除。` })
        deleteTarget.value = null
    } catch (requestError) {
        toastStore.toast({
            variant: 'destructive',
            title: '删除失败',
            description: requestError instanceof ApiRequestError ? requestError.message : '文档删除失败',
        })
    } finally {
        deleting.value = false
    }
}
</script>

<template>
    <div class="flex h-full min-h-0 flex-col gap-5">
        <div class="flex shrink-0 flex-wrap items-center justify-between gap-3">
            <div class="flex flex-wrap items-center gap-3">
                <Button :as="RouterLink" :to="`/knowledge-bases/${knowledgeBase.id}/documents/upload`">
                    <Upload aria-hidden="true" />
                    上传文档
                </Button>
                <span class="text-xs text-muted-foreground">PDF、图片、Excel、Word、Markdown</span>
            </div>

            <div class="relative w-full max-w-sm">
                <Search
                    class="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
                    aria-hidden="true"
                />
                <Input v-model="keyword" class="pl-9" type="search" aria-label="搜索文档名称" placeholder="搜索文档名称" />
            </div>
        </div>

        <Card class="min-h-0 flex-1 gap-0 overflow-hidden py-0">
            <div role="region" aria-label="文档列表" class="min-h-0 flex-1 overflow-y-auto">
                <div class="relative w-full overflow-x-auto">
                    <table class="w-full caption-bottom text-sm">
                        <thead class="bg-muted/50 [&_tr]:border-b">
                            <tr class="border-b transition-colors">
                                <th class="h-10 px-4 text-left align-middle font-medium whitespace-nowrap text-muted-foreground">
                                    文档名称 / ID
                                </th>
                                <th class="h-10 px-4 text-left align-middle font-medium whitespace-nowrap text-muted-foreground">
                                    文档状态
                                </th>
                                <th class="h-10 px-4 text-left align-middle font-medium whitespace-nowrap text-muted-foreground">
                                    处理策略
                                </th>
                                <th class="h-10 px-4 text-left align-middle font-medium whitespace-nowrap text-muted-foreground">切片数</th>
                                <th class="h-10 px-4 text-left align-middle font-medium whitespace-nowrap text-muted-foreground">
                                    导入方式
                                </th>
                                <th class="h-10 px-4 text-left align-middle font-medium whitespace-nowrap text-muted-foreground">
                                    更新时间
                                </th>
                                <th class="h-10 px-4 text-right align-middle font-medium whitespace-nowrap text-muted-foreground">操作</th>
                            </tr>
                        </thead>
                        <tbody class="[&_tr:last-child]:border-0">
                            <tr v-if="loading">
                                <td colspan="7" class="h-24 p-4 text-center align-middle text-muted-foreground">
                                    <span class="inline-flex items-center gap-2">
                                        <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                                        正在加载文档
                                    </span>
                                </td>
                            </tr>
                            <tr v-else-if="error">
                                <td colspan="7" class="h-24 p-4 text-center align-middle text-sm text-destructive">{{ error }}</td>
                            </tr>
                            <tr v-else-if="filteredDocuments.length === 0">
                                <td colspan="7" class="h-24 p-4 text-center align-middle text-muted-foreground">暂无匹配的文档</td>
                            </tr>
                            <template v-else>
                                <tr
                                    v-for="document in filteredDocuments"
                                    :key="document.id"
                                    class="border-b transition-colors hover:bg-muted/50"
                                >
                                    <td class="p-4 align-middle">
                                        <div class="flex items-center gap-3">
                                            <div class="grid size-9 shrink-0 place-items-center rounded-md bg-muted text-muted-foreground">
                                                <FileSpreadsheet class="size-4" aria-hidden="true" />
                                            </div>
                                            <div class="min-w-0">
                                                <RouterLink
                                                    :to="`/knowledge-bases/${knowledgeBase.id}/chunks?documentId=${document.id}`"
                                                    class="inline-flex h-auto items-center justify-start p-0 text-sm font-medium text-primary underline-offset-4 hover:underline"
                                                >
                                                    {{ document.name }}
                                                </RouterLink>
                                                <div class="mt-1 truncate text-xs text-muted-foreground">{{ document.id }}</div>
                                            </div>
                                        </div>
                                    </td>
                                    <td class="p-4 align-middle">
                                        <Badge :variant="document.status === 'failed' ? 'destructive' : 'secondary'">
                                            <CheckCircle2
                                                v-if="document.status === 'chunked' || document.status === 'completed'"
                                                aria-hidden="true"
                                            />
                                            <AlertCircle v-else-if="document.status === 'failed'" aria-hidden="true" />
                                            <LoaderCircle
                                                v-else-if="document.status === 'processing' || document.status === 'embedding'"
                                                class="animate-spin"
                                                aria-hidden="true"
                                            />
                                            <Clock3 v-else aria-hidden="true" />
                                            {{ statusLabels[document.status] }}
                                        </Badge>
                                    </td>
                                    <td class="p-4 align-middle whitespace-nowrap">{{ getStrategyLabel(document.strategy) }}</td>
                                    <td class="p-4 align-middle whitespace-nowrap">{{ document.chunkCount }}</td>
                                    <td class="p-4 align-middle whitespace-nowrap">{{ document.importType }}</td>
                                    <td class="p-4 align-middle whitespace-nowrap">
                                        {{ formatLocalDateTime(new Date(document.updatedAt)) }}
                                    </td>
                                    <td class="p-4 text-right align-middle whitespace-nowrap">
                                        <div class="inline-flex items-center gap-1">
                                            <RouterLink
                                                :to="`/knowledge-bases/${knowledgeBase.id}/chunks?documentId=${document.id}`"
                                                class="inline-flex h-8 items-center justify-center gap-2 rounded-md px-3 text-xs font-medium text-primary underline-offset-4 hover:underline"
                                            >
                                                切片详情
                                            </RouterLink>
                                            <Button
                                                variant="ghost"
                                                size="icon"
                                                :aria-label="`删除${document.name}`"
                                                @click="deleteTarget = document"
                                            >
                                                <Trash2 aria-hidden="true" />
                                            </Button>
                                        </div>
                                    </td>
                                </tr>
                            </template>
                        </tbody>
                    </table>
                </div>
            </div>
        </Card>

        <Dialog :model-value="Boolean(deleteTarget)" @update:model-value="value => !value && !deleting && (deleteTarget = null)">
            <div class="flex flex-col gap-2 text-center sm:text-left">
                <p class="text-lg leading-none font-semibold">删除文档</p>
                <p class="text-sm text-muted-foreground">确定删除“{{ deleteTarget?.name }}”吗？该文档生成的全部切片也会一并删除。</p>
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
