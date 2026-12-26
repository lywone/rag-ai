<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import { SlidersHorizontal } from 'lucide-vue-next'

import Card from '../ui/Card.vue'
import Input from '../ui/Input.vue'
import Label from '../ui/Label.vue'
import Select from '../ui/Select.vue'
import Separator from '../ui/Separator.vue'
import Slider from '../ui/Slider.vue'
import Switch from '../ui/Switch.vue'
import { RERANK_MODELS } from './retrieval-models'

const props = defineProps<{
    topK: number
    minScore: number
    rerank: boolean
    rerankModel: string
}>()

const emit = defineEmits<{
    'update:topK': [value: number]
    'update:minScore': [value: number]
    'update:rerank': [value: boolean]
    'update:rerankModel': [value: string]
}>()

const rerankOptions = RERANK_MODELS.map(model => ({ value: model.value, label: model.label }))

const handleTopKChange = (value: number | string) => {
    emit('update:topK', Math.min(50, Math.max(1, Number(value) || 1)))
}
</script>

<template>
    <Card class="h-fit gap-5 py-5 shadow-none">
        <div class="grid gap-2 px-5">
            <div class="flex items-center gap-2 text-sm leading-none font-semibold">
                <SlidersHorizontal class="size-4" aria-hidden="true" />
                检索参数
            </div>
            <p class="text-sm text-muted-foreground">调整参数并预览知识库命中效果</p>
        </div>

        <div class="grid gap-5 px-5">
            <div class="grid gap-3">
                <div class="grid gap-2 sm:grid-cols-[minmax(0,1fr)_5rem] sm:items-center">
                    <Label for="top-k">最大召回数量</Label>
                    <Input
                        id="top-k"
                        class="w-full text-center"
                        type="number"
                        :min="1"
                        :max="50"
                        :model-value="props.topK"
                        @update:model-value="handleTopKChange"
                    />
                </div>
                <Slider
                    aria-label="最大召回数量"
                    :min="1"
                    :max="50"
                    :step="1"
                    :model-value="props.topK"
                    @update:model-value="handleTopKChange"
                />
            </div>

            <Separator />

            <div class="grid gap-3">
                <div class="grid gap-2 sm:grid-cols-[minmax(0,1fr)_5rem] sm:items-center">
                    <Label>最低相似度</Label>
                    <Input class="w-full text-center" :model-value="props.minScore.toFixed(2)" readonly aria-label="最低相似度数值" />
                </div>
                <Slider
                    aria-label="最低相似度"
                    :min="0"
                    :max="1"
                    :step="0.01"
                    :model-value="props.minScore"
                    @update:model-value="value => emit('update:minScore', Number(value))"
                />
            </div>

            <Separator />

            <div class="flex items-center justify-between gap-4">
                <Label for="rerank">混排模型</Label>
                <Switch
                    id="rerank"
                    aria-label="混排模型"
                    :model-value="props.rerank"
                    @update:model-value="value => emit('update:rerank', value)"
                />
            </div>

            <div v-if="props.rerank" class="grid gap-2">
                <Label>选择混排模型</Label>
                <Select
                    aria-label="选择混排模型"
                    :options="rerankOptions"
                    :model-value="props.rerankModel"
                    @update:model-value="value => emit('update:rerankModel', value)"
                />
            </div>

            <div class="grid gap-2">
                <Label for="dense-weight">Dense Weight</Label>
                <Input id="dense-weight" model-value="0.50" readonly />
            </div>
        </div>
    </Card>
</template>
