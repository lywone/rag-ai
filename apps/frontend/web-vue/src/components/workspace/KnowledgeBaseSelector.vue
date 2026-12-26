<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { KnowledgeBase } from '@yw-rag-ai/contracts'
import { BookOpen, Check, LoaderCircle, Plus, RefreshCw, Settings2, Trash2 } from 'lucide-vue-next'
import { computed, ref } from 'vue'

import type { SelectedKnowledgeBase } from '../../lib/types'
import Badge from '../ui/Badge.vue'
import Button from '../ui/Button.vue'
import Card from '../ui/Card.vue'
import Dialog from '../ui/Dialog.vue'
import Input from '../ui/Input.vue'
import Label from '../ui/Label.vue'
import Slider from '../ui/Slider.vue'
import Toggle from '../ui/Toggle.vue'

const MAX_KNOWLEDGE_BASES = 15

const props = defineProps<{
    knowledgeBases: KnowledgeBase[]
    selected: SelectedKnowledgeBase[]
    loading: boolean
    error: string
}>()

const emit = defineEmits<{
    change: [selected: SelectedKnowledgeBase[]]
    retry: []
}>()

const addDialogOpen = ref(false)
const draftIds = ref<number[]>([])
const weightTargetId = ref<number | null>(null)
const draftWeight = ref(1)

const selectedIds = computed(() => new Set(props.selected.map(item => item.knowledgeBase.id)))
const candidates = computed(() => props.knowledgeBases.filter(item => !selectedIds.value.has(item.id)))
const weightTarget = computed(() => props.selected.find(item => item.knowledgeBase.id === weightTargetId.value))

const closeAddDialog = () => {
    addDialogOpen.value = false
    draftIds.value = []
}

const openAddDialog = () => {
    draftIds.value = []
    addDialogOpen.value = true
}

const handleCandidateChange = (knowledgeBaseId: number, pressed: boolean) => {
    if (!pressed) {
        draftIds.value = draftIds.value.filter(id => id !== knowledgeBaseId)
        return
    }

    if (props.selected.length + draftIds.value.length >= MAX_KNOWLEDGE_BASES) {
        return
    }

    draftIds.value = [...draftIds.value, knowledgeBaseId]
}

const handleAdd = () => {
    const additions = props.knowledgeBases
        .filter(item => draftIds.value.includes(item.id))
        .map(knowledgeBase => ({ knowledgeBase, weight: 1 }))
    emit('change', [...props.selected, ...additions])
    closeAddDialog()
}

const openWeightDialog = (item: SelectedKnowledgeBase) => {
    weightTargetId.value = item.knowledgeBase.id
    draftWeight.value = item.weight
}

const handleWeightSave = () => {
    if (!weightTarget.value) {
        return
    }

    emit(
        'change',
        props.selected.map(item =>
            item.knowledgeBase.id === weightTarget.value?.knowledgeBase.id ? { ...item, weight: draftWeight.value } : item
        )
    )
    weightTargetId.value = null
}

const removeSelected = (item: SelectedKnowledgeBase) => {
    emit(
        'change',
        props.selected.filter(current => current.knowledgeBase.id !== item.knowledgeBase.id)
    )
}
</script>

<template>
    <Card class="h-fit gap-3 py-4 shadow-none">
        <div class="flex flex-row items-center justify-between gap-3 px-4">
            <div class="text-sm leading-none font-semibold">
                知识库
                <span class="font-normal text-muted-foreground">({{ selected.length }}/{{ MAX_KNOWLEDGE_BASES }})</span>
            </div>
            <Button
                variant="ghost"
                size="sm"
                class="h-7 px-2"
                :disabled="loading || selected.length >= MAX_KNOWLEDGE_BASES"
                @click="openAddDialog"
            >
                <Plus aria-hidden="true" />
                添加
            </Button>
        </div>

        <div class="grid gap-2 px-4">
            <div v-if="loading" class="flex items-center justify-center gap-2 py-3 text-xs text-muted-foreground">
                <LoaderCircle class="size-4 animate-spin" aria-hidden="true" />
                正在加载知识库
            </div>

            <div v-else-if="error" class="grid justify-items-center gap-2 py-3 text-center">
                <p role="alert" class="text-xs text-destructive">{{ error }}</p>
                <Button variant="outline" size="sm" @click="emit('retry')">
                    <RefreshCw aria-hidden="true" />
                    重新加载
                </Button>
            </div>

            <template v-else-if="selected.length > 0">
                <div
                    v-for="item in selected"
                    :key="item.knowledgeBase.id"
                    class="grid min-w-0 grid-cols-[auto_minmax(0,1fr)_auto_auto_auto] items-center gap-2 rounded-md border bg-muted/30 p-2.5"
                >
                    <div class="grid size-8 shrink-0 place-items-center rounded-md border bg-background text-muted-foreground">
                        <BookOpen class="size-4" aria-hidden="true" />
                    </div>
                    <div class="min-w-0">
                        <p class="truncate text-sm font-medium">{{ item.knowledgeBase.name }}</p>
                        <p class="mt-0.5 truncate text-xs text-muted-foreground">{{ item.knowledgeBase.description || '暂无描述' }}</p>
                    </div>
                    <Badge variant="secondary" class="h-6 px-1.5">权重 {{ item.weight.toFixed(1) }}</Badge>
                    <Button
                        variant="ghost"
                        size="icon"
                        class="size-7"
                        :aria-label="`设置${item.knowledgeBase.name}权重`"
                        @click="openWeightDialog(item)"
                    >
                        <Settings2 aria-hidden="true" />
                    </Button>
                    <Button
                        variant="ghost"
                        size="icon"
                        class="size-7"
                        :aria-label="`移除${item.knowledgeBase.name}`"
                        @click="removeSelected(item)"
                    >
                        <Trash2 aria-hidden="true" />
                    </Button>
                </div>
            </template>

            <div v-else class="rounded-md border border-dashed px-3 py-4 text-center text-xs text-muted-foreground">
                添加需要参与检索的知识库
            </div>
        </div>
    </Card>

    <Dialog v-model="addDialogOpen" @update:model-value="value => !value && closeAddDialog()">
        <div class="flex flex-col gap-2 text-center sm:text-left">
            <p class="text-lg leading-none font-semibold">添加知识库</p>
            <p class="text-sm text-muted-foreground">选择参与本次检索调试的知识库，最多可添加 {{ MAX_KNOWLEDGE_BASES }} 个。</p>
        </div>
        <div class="grid max-h-80 gap-2 overflow-y-auto py-1">
            <div v-if="candidates.length === 0" class="rounded-md border border-dashed py-8 text-center text-sm text-muted-foreground">
                暂无可添加的知识库
            </div>
            <template v-else>
                <Toggle
                    v-for="item in candidates"
                    :key="item.id"
                    variant="outline"
                    :pressed="draftIds.includes(item.id)"
                    class="h-auto w-full justify-start gap-2 rounded-md p-2.5 text-left whitespace-normal"
                    @update:pressed="pressed => handleCandidateChange(item.id, pressed)"
                >
                    <div class="grid size-8 shrink-0 place-items-center rounded-md border bg-background text-muted-foreground">
                        <BookOpen class="size-4" aria-hidden="true" />
                    </div>
                    <div class="min-w-0 flex-1">
                        <p class="truncate font-medium text-foreground">{{ item.name }}</p>
                        <p class="mt-0.5 truncate text-xs font-normal text-muted-foreground">
                            {{ item.description || `文档 ${item.documentCount} · 切片 ${item.chunkCount}` }}
                        </p>
                    </div>
                    <Check v-if="draftIds.includes(item.id)" class="text-primary" aria-hidden="true" />
                </Toggle>
            </template>
        </div>
        <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button variant="outline" size="sm" @click="closeAddDialog">取消</Button>
            <Button size="sm" :disabled="draftIds.length === 0" @click="handleAdd">添加所选知识库</Button>
        </div>
    </Dialog>

    <Dialog :model-value="Boolean(weightTarget)" @update:model-value="value => !value && (weightTargetId = null)">
        <div class="flex flex-col gap-2 text-center sm:text-left">
            <p class="text-lg leading-none font-semibold">设置知识库权重</p>
            <p class="text-sm text-muted-foreground">权重越高，这个知识库中的命中内容在结果中的排序越靠前。</p>
        </div>
        <div class="grid gap-4 py-2">
            <div class="flex items-center justify-between gap-3">
                <Label>{{ weightTarget?.knowledgeBase.name }}</Label>
                <Input class="w-20 text-center" :model-value="draftWeight.toFixed(1)" readonly aria-label="知识库权重" />
            </div>
            <Slider
                aria-label="调整知识库权重"
                :min="0.1"
                :max="1"
                :step="0.1"
                :model-value="draftWeight"
                @update:model-value="value => (draftWeight = Number(value))"
            />
        </div>
        <div class="flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
            <Button variant="outline" @click="weightTargetId = null">取消</Button>
            <Button @click="handleWeightSave">保存</Button>
        </div>
    </Dialog>
</template>
