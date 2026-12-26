<!--
  Copyright (c) 2026 LYY
  All rights reserved.
-->

<script setup lang="ts">
import type { ChunkStrategy } from '@yw-rag-ai/contracts'
import { FileText, Upload, X } from 'lucide-vue-next'
import { computed, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'

import Button from '../../components/ui/Button.vue'
import Input from '../../components/ui/Input.vue'
import Label from '../../components/ui/Label.vue'
import { useKnowledgeBaseContext } from '../../layouts/knowledge-base-context'
import { ApiRequestError } from '../../services/api'
import { processDocument, uploadDocument, vectorizeDocument } from '../../services/documents'
import { useToastStore } from '../../stores/toast'
import ChunkStrategySelector from './ChunkStrategySelector.vue'
import { acceptedDocumentTypes, supportedDocumentExtensions } from './document-model'

const knowledgeBase = useKnowledgeBaseContext()
const router = useRouter()
const toastStore = useToastStore()

const file = ref<File | null>(null)
const strategy = ref<ChunkStrategy>('intelligent')
const chunkSize = ref('1000')
const chunkOverlap = ref('100')
const fileError = ref('')
const configError = ref('')
const uploadError = ref('')
const isSubmitting = ref(false)

const documentsPath = computed(() => `/knowledge-bases/${knowledgeBase.value.id}/documents`)

const handleFileChange = (event: Event) => {
    const input = event.target as HTMLInputElement
    const selectedFile = input.files?.[0]

    if (!selectedFile) {
        return
    }

    const extension = selectedFile.name.split('.').pop()?.toLocaleLowerCase() ?? ''
    if (!supportedDocumentExtensions.includes(extension)) {
        file.value = null
        fileError.value = '请选择 PDF、图片、Excel、Word 或 Markdown 文件'
        input.value = ''
        return
    }

    file.value = selectedFile
    fileError.value = ''
    input.value = ''
}

const handleComplete = async () => {
    if (!file.value) {
        fileError.value = '请先选择需要上传的文档'
        return
    }

    const normalizedChunkSize = Number(chunkSize.value)
    const normalizedChunkOverlap = Number(chunkOverlap.value)
    if (
        !Number.isInteger(normalizedChunkSize) ||
        normalizedChunkSize < 100 ||
        normalizedChunkSize > 4000 ||
        !Number.isInteger(normalizedChunkOverlap) ||
        normalizedChunkOverlap < 0 ||
        normalizedChunkOverlap >= normalizedChunkSize
    ) {
        configError.value = '切片长度需为 100-4000，重叠长度需小于切片长度'
        return
    }

    isSubmitting.value = true
    uploadError.value = ''
    try {
        const uploadResponse = await uploadDocument(knowledgeBase.value.id, file.value, {
            strategy: strategy.value,
            chunkSize: normalizedChunkSize,
            chunkOverlap: normalizedChunkOverlap,
        })
        await processDocument(knowledgeBase.value.id, uploadResponse.data.id)
        await vectorizeDocument(knowledgeBase.value.id, uploadResponse.data.id)
        toastStore.toast({
            variant: 'success',
            title: '文档导入完成',
            description: `${file.value.name} 已完成上传、切片和向量化。`,
        })
        void router.push(documentsPath.value)
    } catch (requestError) {
        const message = requestError instanceof ApiRequestError ? requestError.message : '文档导入失败，请稍后重试'
        uploadError.value = message
        toastStore.toast({ variant: 'destructive', title: '文档导入失败', description: message })
    } finally {
        isSubmitting.value = false
    }
}
</script>

<template>
    <div class="flex h-full min-h-0 flex-col">
        <div class="min-h-0 flex-1 overflow-y-auto">
            <div class="grid gap-8 pb-8">
                <section class="grid gap-4" aria-labelledby="upload-file-title">
                    <div class="grid gap-1">
                        <h3 id="upload-file-title" class="text-sm font-semibold">选择文档</h3>
                        <p class="text-xs text-muted-foreground">PDF、图片、Excel、Word、Markdown</p>
                    </div>

                    <div v-if="file" class="flex min-h-20 items-center justify-between gap-4 rounded-lg border px-4 py-3">
                        <div class="flex min-w-0 items-center gap-3">
                            <div class="grid size-9 shrink-0 place-items-center rounded-md bg-muted text-muted-foreground">
                                <FileText class="size-4" aria-hidden="true" />
                            </div>
                            <div class="min-w-0">
                                <p class="truncate text-sm font-medium">{{ file.name }}</p>
                                <p class="text-xs text-muted-foreground">{{ Math.max(1, Math.ceil(file.size / 1024)) }} KB</p>
                            </div>
                        </div>
                        <Button variant="ghost" size="icon" aria-label="移除文档" @click="file = null">
                            <X aria-hidden="true" />
                        </Button>
                    </div>

                    <div v-else class="grid min-h-36 place-items-center rounded-lg border border-dashed p-6 text-center">
                        <div class="grid justify-items-center gap-3">
                            <Upload class="size-6 text-muted-foreground" aria-hidden="true" />
                            <Button as="label" for="upload-document-file" variant="outline">选择文件</Button>
                            <input
                                id="upload-document-file"
                                class="hidden"
                                type="file"
                                :accept="acceptedDocumentTypes"
                                aria-label="选择上传文档"
                                @change="handleFileChange"
                            />
                        </div>
                    </div>
                    <p v-if="fileError" role="alert" class="text-sm text-destructive">{{ fileError }}</p>
                </section>

                <section class="grid gap-4" aria-labelledby="chunk-strategy-title">
                    <div class="grid gap-1">
                        <h3 id="chunk-strategy-title" class="text-sm font-semibold">选择切分方式</h3>
                        <p class="text-xs text-muted-foreground">选择一种适合当前文档结构的处理方式。</p>
                    </div>
                    <ChunkStrategySelector v-model="strategy" />
                </section>

                <section class="grid gap-4" aria-labelledby="chunk-config-title">
                    <div class="grid gap-1">
                        <h3 id="chunk-config-title" class="text-sm font-semibold">切分参数</h3>
                        <p class="text-xs text-muted-foreground">
                            {{
                                strategy === 'intelligent'
                                    ? '优先保留文件结构，仅在单个结构单元超长时按以下参数继续切分。'
                                    : '配置生成切片的长度和上下文重叠范围。'
                            }}
                        </p>
                    </div>
                    <div class="grid gap-4 sm:grid-cols-2">
                        <div class="grid gap-2">
                            <Label for="chunk-size">切片长度</Label>
                            <Input
                                id="chunk-size"
                                v-model="chunkSize"
                                type="number"
                                :min="100"
                                :max="4000"
                                @update:model-value="configError = ''"
                            />
                        </div>
                        <div class="grid gap-2">
                            <Label for="chunk-overlap">重叠长度</Label>
                            <Input
                                id="chunk-overlap"
                                v-model="chunkOverlap"
                                type="number"
                                :min="0"
                                @update:model-value="configError = ''"
                            />
                        </div>
                    </div>
                    <p v-if="configError" role="alert" class="text-sm text-destructive">{{ configError }}</p>
                    <p v-if="uploadError" role="alert" class="text-sm text-destructive">{{ uploadError }}</p>
                </section>
            </div>
        </div>

        <div
            role="group"
            aria-label="导入操作"
            class="-mx-4 flex shrink-0 justify-end gap-3 border-t bg-background px-4 py-4 sm:-mx-6 sm:px-6"
        >
            <Button variant="outline" :as="RouterLink" :to="documentsPath">取消</Button>
            <Button :disabled="!file || isSubmitting" @click="handleComplete">
                {{ isSubmitting ? '处理中...' : '完成' }}
            </Button>
        </div>
    </div>
</template>
