/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.retrieval;

import com.yw.rag.common.ApiSuccess;
import com.yw.rag.security.AuthenticatedUser;
import com.yw.rag.security.CurrentUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/retrieval")
@RequiredArgsConstructor
public class RetrievalController {

    private final RetrievalService retrievalService;

    @PostMapping("/search")
    public ApiSuccess<RetrievalData> search(
            @Valid @RequestBody RetrievalSearch body, @CurrentUser AuthenticatedUser user) {
        return ApiSuccess.of(retrievalService.search(user.id(), body));
    }
}
