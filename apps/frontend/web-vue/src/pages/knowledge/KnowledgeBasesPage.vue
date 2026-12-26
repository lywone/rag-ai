<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { KnowledgeBase } from '@yw-rag-ai/contracts'
import { Database, FileText, Layers3, LoaderCircle, Pencil, Plus, RefreshCw, Search, Trash2 } from 'lucide-vue-next'
import { computed, onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'

import Button from '../../components/ui/Button.vue'
import Card from '../../components/ui/Card.vue'
import Dialog from '../../components/ui/Dialog.vue'
import Input from '../../components/ui/Input.vue'
import Label from '../../components/ui/Label.vue'
import Textarea from '../../components/ui/Textarea.vue'
import Tooltip from '../../components/ui/Tooltip.vue'
import WorkspacePage from '../../components/workspace/WorkspacePage.vue'
import { ApiRequestError } from '../../services/api'
import { createKnowledgeBase, deleteKnowledgeBase, listKnowledgeBases, updateKnowledgeBase } from '../../services/knowledge-bases'
import { useToastStore } from '../../stores/toast'

const toastStore = useToastStore()

const knowledgeBases = ref<KnowledgeBase[]>([])
const keyword = ref('')
const dialogOpen = ref(false)
const editingKnowledgeBase = ref<KnowledgeBase | null>(null)
const deleteTarget = ref<KnowledgeBase | null>(null)
const name = ref('')
const description = ref('')
const loading = ref(true)
const submitting = ref(false)
const deleting = ref(false)
const loadError = ref('')
const formError = ref('')

const getErrorMessage = (error: unknown) => (error instanceof ApiRequestError ? error.message : '请求失败，请稍后重试')

const formatUpdatedDate = (value: string) =>
    new Intl.DateTimeFormat('zh-CN', {
        year: 'numeric',
        month: '2-digit',
        day: '2-digit',
    }).format(new Date(value))

const filteredKnowledgeBases = computed(() => {
    const normalizedKeyword = keyword.value.trim().toLocaleLowerCase()
    return knowledgeBases.value.filter(item => item.name.toLocaleLowerCase().includes(normalizedKeyword))
})

const loadKnowledgeBases = async () => {
    loading.value = true
    loadError.value = ''

    try {
        const response = await listKnowledgeBases()
        knowledgeBases.value = response.data
    } catch (error) {
        loadError.value = getErrorMessage(error)
    } finally {
        loading.value = false
    }
}

onMounted(() => {
    void loadKnowledgeBases()
})

const resetForm = () => {
    editingKnowledgeBase.value = null
    name.value = ''
    description.value = ''
    formError.value = ''
}

const handleDialogOpenChange = (open: boolean) => {
    dialogOpen.value = open

    if (!open) {
        resetForm()
    }
}

const openCreateDialog = () => {
    resetForm()
    dialogOpen.value = true
}

const openEditDialog = (knowledgeBase: KnowledgeBase) => {
    editingKnowledgeBase.value = knowledgeBase
    name.value = knowledgeBase.name
    description.value = knowledgeBase.description ?? ''
    formError.value = ''
    dialogOpen.value = true
}

const handleSubmit = async () => {
    const normalizedName = name.value.trim()
    if (!normalizedName) {
        return
    }

    submitting.value = true
    formError.value = ''

    try {
        const input = { name: normalizedName, description: description.value.trim() }
        if (editingKnowledgeBase.value) {
            const response = await updateKnowledgeBase(editingKnowledgeBase.value.id, input)
            knowledgeBases.value = knowledgeBases.value.map(item => (item.id === response.data.id ? response.data : item))
            toastStore.toast({
                variant: 'success',
                title: '知识库已更新',
                description: `${response.data.name} 的信息已保存。`,
            })
        } else {
            const response = await createKnowledgeBase(input)
            knowledgeBases.value = [response.data, ...knowledgeBases.value]
            toastStore.toast({
                variant: 'success',
                title: '知识库创建成功',
                description: `${response.data.name} 已添加到知识库列表。`,
            })
        }

        dialogOpen.value = false
        resetForm()
    } catch (error) {
        formError.value = getErrorMessage(error)
    } finally {
        submitting.value = false
    }
}

const handleDelete = async () => {
    if (!deleteTarget.value) {
        return
    }

    const target = deleteTarget.value
    deleting.value = true
    try {
        await deleteKnowledgeBase(target.id)
        knowledgeBases.value = knowledgeBases.value.filter(item => item.id !== target.id)
        toastStore.toast({ variant: 'success', title: '知识库已删除', description: `${target.name} 已从列表中移除。` })
        deleteTarget.value = null
    } catch (error) {
        toastStore.toast({ variant: 'destructive', title: '删除失败', description: getErrorMessage(error) })
    } finally {
        deleting.value = false
    }
}
</script>

<template>
    <WorkspacePage title="知识库">
        <div class="grid gap-6">
            <div class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
                <div class="flex flex-wrap items-center gap-3">
                    <Button @click="openCreateDialog">
                        <Plus aria-hidden="true" />
                        创建知识库
                    </Button>
                    <span class="text-sm text-muted-foreground">共 {{ knowledgeBases.length }} 个知识库</span>
                </div>

                <div class="relative w-full sm:max-w-sm">
                    <Search
                        class="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground"
                        aria-hidden="true"
                    />
                    <Input v-model="keyword" class="pl-9" type="search" aria-label="搜索知识库名称" placeholder="搜索知识库名称" />
                </div>
            </div>

            <div v-if="loading" class="flex min-h-96 items-center justify-center gap-2 text-sm text-muted-foreground">
                <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                正在加载知识库
            </div>

            <Card v-else-if="loadError">
                <div class="grid place-items-center gap-3 py-12 text-center">
                    <p role="alert" class="text-sm text-destructive">{{ loadError }}</p>
                    <Button variant="outline" size="sm" @click="loadKnowledgeBases">
                        <RefreshCw aria-hidden="true" />
                        重新加载
                    </Button>
                </div>
            </Card>

            <div v-else-if="filteredKnowledgeBases.length > 0" class="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
                <Card
                    v-for="item in filteredKnowledgeBases"
                    :key="item.id"
                    class="relative h-full cursor-pointer gap-6 transition-colors hover:bg-muted/40"
                >
                    <RouterLink
                        :to="`/knowledge-bases/${item.id}`"
                        :aria-label="`管理${item.name}`"
                        class="absolute inset-0 z-10 rounded-lg focus-visible:ring-2 focus-visible:ring-ring focus-visible:ring-offset-2 focus-visible:outline-none"
                    />
                    <div class="grid auto-rows-min grid-rows-[auto_auto] items-start gap-1.5 px-6">
                        <div class="flex items-start justify-between gap-4">
                            <div class="min-w-0">
                                <div class="truncate text-base leading-none font-semibold">{{ item.name }}</div>
                                <p class="mt-2 line-clamp-2 min-h-10 text-sm text-muted-foreground">{{ item.description || '暂无描述' }}</p>
                            </div>
                            <div class="relative z-20 flex shrink-0 items-center gap-1">
                                <Tooltip content="编辑知识库">
                                    <Button variant="ghost" size="icon" :aria-label="`编辑${item.name}`" @click="openEditDialog(item)">
                                        <Pencil aria-hidden="true" />
                                    </Button>
                                </Tooltip>
                                <Tooltip content="删除知识库">
                                    <Button variant="ghost" size="icon" :aria-label="`删除${item.name}`" @click="deleteTarget = item">
                                        <Trash2 aria-hidden="true" />
                                    </Button>
                                </Tooltip>
                            </div>
                        </div>
                    </div>
                    <div class="grid gap-4 px-6">
                        <div class="grid grid-cols-2 gap-3 text-sm">
                            <div class="flex items-center gap-2 text-muted-foreground">
                                <FileText class="size-4" aria-hidden="true" />
                                <span>文档 {{ item.documentCount }}</span>
                            </div>
                            <div class="flex items-center gap-2 text-muted-foreground">
                                <Layers3 class="size-4" aria-hidden="true" />
                                <span>切片 {{ item.chunkCount }}</span>
                            </div>
                        </div>
                        <p class="text-xs text-muted-foreground">更新于 {{ formatUpdatedDate(item.updatedAt) }}</p>
                    </div>
                </Card>
            </div>

            <div v-else class="grid min-h-96 place-items-center text-center">
                <div class="grid justify-items-center gap-3 text-muted-foreground">
                    <Database class="size-8" aria-hidden="true" />
                    <div class="grid gap-1">
                        <p class="text-sm font-medium text-foreground">{{ keyword.trim() ? '未找到知识库' : '暂无知识库' }}</p>
                        <p class="text-sm">{{ keyword.trim() ? '请尝试其他知识库名称。' : '创建一个知识库，开始管理你的内容。' }}</p>
                    </div>
                </div>
            </div>
        </div>

        <Dialog v-model="dialogOpen" @update:model-value="handleDialogOpenChange">
            <form class="grid gap-4" @submit.prevent="handleSubmit">
                <div class="flex flex-col gap-2 text-center sm:text-left">
                    <p class="text-lg leading-none font-semibold">{{ editingKnowledgeBase ? '编辑知识库' : '创建知识库' }}</p>
                    <p class="text-sm text-muted-foreground">
                        {{ editingKnowledgeBase ? '修改知识库的名称和描述。' : '填写知识库的名称和描述。' }}
                    </p>
                </div>

                <div class="grid gap-2">
                    <Label for="knowledge-base-name">知识库名称</Label>
                    <Input
                        id="knowledge-base-name"
                        v-model="name"
                        autofocus
                        placeholder="请输入知识库名称"
                        :maxlength="100"
                        @update:model-value="formError = ''"
                    />
                </div>

                <div class="grid gap-2">
                    <Label for="knowledge-base-description">描述</Label>
                    <Textarea
                        id="knowledge-base-description"
                        v-model="description"
                        placeholder="请输入知识库描述"
                        :maxlength="1000"
                        @update:model-value="formError = ''"
                    />
                </div>

                <p v-if="formError" role="alert" class="text-sm text-destructive">{{ formError }}</p>

                <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
                    <Button type="button" variant="outline" :disabled="submitting" @click="handleDialogOpenChange(false)">取消</Button>
                    <Button type="submit" :disabled="!name.trim() || submitting">
                        <LoaderCircle v-if="submitting" class="animate-spin" aria-hidden="true" />
                        {{ editingKnowledgeBase ? '保存' : '创建' }}
                    </Button>
                </div>
            </form>
        </Dialog>

        <Dialog :model-value="Boolean(deleteTarget)" @update:model-value="value => !value && !deleting && (deleteTarget = null)">
            <div class="flex flex-col gap-2 text-center sm:text-left">
                <p class="text-lg leading-none font-semibold">删除知识库</p>
                <p class="text-sm text-muted-foreground">确定删除“{{ deleteTarget?.name }}”吗？该操作将同时移除这个知识库下关联的数据。</p>
            </div>
            <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
                <Button type="button" variant="outline" :disabled="deleting" @click="deleteTarget = null">取消</Button>
                <Button type="button" variant="destructive" :disabled="deleting" @click="handleDelete">
                    <LoaderCircle v-if="deleting" class="animate-spin" aria-hidden="true" />
                    确认删除
                </Button>
            </div>
        </Dialog>
    </WorkspacePage>
</template>
