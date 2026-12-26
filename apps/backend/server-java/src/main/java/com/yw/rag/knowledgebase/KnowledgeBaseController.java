/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgebase;

import com.yw.rag.common.ApiSuccess;
import com.yw.rag.common.DeleteResult;
import com.yw.rag.security.AuthenticatedUser;
import com.yw.rag.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/knowledge-bases")
@RequiredArgsConstructor
public class KnowledgeBaseController {

    private final KnowledgeBaseService knowledgeBaseService;

    @GetMapping
    public ApiSuccess<List<KnowledgeBaseRead>> list(@CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(knowledgeBaseService.list(user.id()));
    }

    @GetMapping("/{knowledgeBaseId}")
    public ApiSuccess<KnowledgeBaseRead> find(
            @PathVariable long knowledgeBaseId, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(knowledgeBaseService.find(user.id(), knowledgeBaseId));
    }

    @PostMapping
    public ApiSuccess<KnowledgeBaseRead> create(
            @Valid @RequestBody CreateKnowledgeBase body, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(knowledgeBaseService.create(user.id(), body));
    }

    @PatchMapping("/{knowledgeBaseId}")
    public ApiSuccess<KnowledgeBaseRead> update(
            @PathVariable long knowledgeBaseId,
            @Valid @RequestBody UpdateKnowledgeBase body,
            @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(knowledgeBaseService.update(user.id(), knowledgeBaseId, body));
    }

    @DeleteMapping("/{knowledgeBaseId}")
    public ApiSuccess<DeleteResult> delete(
            @PathVariable long knowledgeBaseId, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(knowledgeBaseService.delete(user.id(), knowledgeBaseId));
    }
}
