/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.document;

import com.yw.rag.common.ApiSuccess;
import com.yw.rag.common.ChunkStrategy;
import com.yw.rag.common.DeleteResult;
import com.yw.rag.security.AuthenticatedUser;
import com.yw.rag.security.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/api/knowledge-bases/{knowledgeBaseId}")
@RequiredArgsConstructor
public class DocumentController {

    private final DocumentService documentService;

    @GetMapping("/documents")
    public ApiSuccess<List<DocumentRead>> listDocuments(
            @PathVariable long knowledgeBaseId, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(documentService.listDocuments(user.id(), knowledgeBaseId));
    }

    @PostMapping("/documents")
    public ApiSuccess<DocumentRead> uploadDocument(
            @PathVariable long knowledgeBaseId,
            @CurrentUser AuthenticatedUser user,
            @RequestPart("file") MultipartFile file,
            @RequestParam(name = "strategy", defaultValue = "intelligent") ChunkStrategy strategy,
            @RequestParam(name = "chunkSize", defaultValue = "1000")
                    @Min(value = 100, message = "切片长度不能小于 100")
                    @Max(value = 4000, message = "切片长度不能大于 4000")
                    int chunkSize,
            @RequestParam(name = "chunkOverlap", defaultValue = "100")
                    @Min(value = 0, message = "重叠长度不能小于 0")
                    @Max(value = 3999, message = "重叠长度不能大于 3999")
                    int chunkOverlap) {
        return ApiSuccess.of(
                documentService.upload(user.id(), knowledgeBaseId, file, strategy, chunkSize, chunkOverlap));
    }

    @PostMapping("/documents/{documentId}/process")
    public ApiSuccess<DocumentRead> processDocument(
            @PathVariable long knowledgeBaseId,
            @PathVariable long documentId,
            @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(documentService.process(user.id(), knowledgeBaseId, documentId));
    }

    @PostMapping("/documents/{documentId}/vectorize")
    public ApiSuccess<DocumentRead> vectorizeDocument(
            @PathVariable long knowledgeBaseId,
            @PathVariable long documentId,
            @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(documentService.vectorize(user.id(), knowledgeBaseId, documentId));
    }

    @DeleteMapping("/documents/{documentId}")
    public ApiSuccess<DeleteResult> deleteDocument(
            @PathVariable long knowledgeBaseId,
            @PathVariable long documentId,
            @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(documentService.deleteDocument(user.id(), knowledgeBaseId, documentId));
    }

    @GetMapping("/chunks")
    public ApiSuccess<List<ChunkRead>> listChunks(
            @PathVariable long knowledgeBaseId, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(documentService.listChunks(user.id(), knowledgeBaseId));
    }

    @PatchMapping("/chunks/{chunkId}/enabled")
    public ApiSuccess<ChunkRead> updateChunkEnabled(
            @PathVariable long knowledgeBaseId,
            @PathVariable long chunkId,
            @Valid @RequestBody UpdateChunkEnabled body,
            @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(documentService.updateChunkEnabled(
                user.id(), knowledgeBaseId, chunkId, body.enabled()));
    }

    @DeleteMapping("/chunks/{chunkId}")
    public ApiSuccess<DeleteResult> deleteChunk(
            @PathVariable long knowledgeBaseId,
            @PathVariable long chunkId,
            @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(documentService.deleteChunk(user.id(), knowledgeBaseId, chunkId));
    }
}
