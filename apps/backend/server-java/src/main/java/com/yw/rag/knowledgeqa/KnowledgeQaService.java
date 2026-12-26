/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.knowledgeqa;

import com.yw.rag.ai.AiEngineException;
import com.yw.rag.ai.ChatEngine;
import com.yw.rag.ai.ChatEvent;
import com.yw.rag.ai.KnowledgeSource;
import com.yw.rag.common.AppException;
import com.yw.rag.common.SseEmitterSupport;
import com.yw.rag.retrieval.RetrievalData;
import com.yw.rag.retrieval.RetrievalResult;
import com.yw.rag.retrieval.RetrievalSearch;
import com.yw.rag.retrieval.RetrievalService;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeQaService {

    private final RetrievalService retrievalService;
    private final ChatEngine chatEngine;
    private final SseEmitterSupport sseEmitterSupport;
    private final ExecutorService streamingExecutor;

    public KnowledgeQaData chat(long ownerId, RetrievalSearch input) {
        RetrievalData retrieval = retrievalService.search(ownerId, input);
        String answer;
        try {
            answer = chatEngine.answer(retrieval.query(), toSources(retrieval.results()));
        } catch (AiEngineException exception) {
            throw new AppException.BadRequest(exception.getMessage());
        }
        return new KnowledgeQaData(retrieval.query(), answer, retrieval.results(), retrieval.params());
    }

    public SseEmitter stream(long ownerId, RetrievalSearch input) {
        SseEmitter emitter = sseEmitterSupport.createEmitter();
        streamInto(emitter, ownerId, input, "知识问答服务请求失败");
        return emitter;
    }

    /**
     * 复用已创建的 SseEmitter，先写业务自定义事件再写入检索与模型事件。
     */
    public void streamInto(SseEmitter emitter, long ownerId, RetrievalSearch input, String fallbackMessage) {
        streamingExecutor.submit(() -> run(emitter, ownerId, input, fallbackMessage));
    }

    private void run(SseEmitter emitter, long ownerId, RetrievalSearch input, String fallbackMessage) {
        long startedAt = System.nanoTime();
        try {
            RetrievalData retrieval = retrievalService.search(ownerId, input);
            sseEmitterSupport.send(
                    emitter,
                    "retrieval",
                    Map.of("type", "retrieval", "query", retrieval.query(), "sources", retrieval.results()));

            Integer inputTokens = null;
            Integer outputTokens = null;
            for (ChatEvent event : chatEngine
                    .streamAnswer(retrieval.query(), toSources(retrieval.results()))
                    .toIterable()) {
                switch (event.type()) {
                    case "reasoning" -> sseEmitterSupport.send(
                            emitter, "reasoning_delta", contentEvent("reasoning_delta", event.content()));
                    case "answer" -> sseEmitterSupport.send(
                            emitter, "answer_delta", contentEvent("answer_delta", event.content()));
                    case "usage" -> {
                        inputTokens = event.inputTokens();
                        outputTokens = event.outputTokens();
                    }
                    default -> {
                        // 未知事件类型直接忽略，保持与 FastAPI 侧一致的容错行为
                    }
                }
            }

            Map<String, Object> stats = new HashMap<>();
            stats.put("durationMs", (System.nanoTime() - startedAt) / 1_000_000L);
            stats.put("inputTokens", inputTokens);
            stats.put("outputTokens", outputTokens);
            sseEmitterSupport.send(emitter, "done", Map.of("type", "done", "stats", stats));
            emitter.complete();
        } catch (AppException | AiEngineException exception) {
            sendError(emitter, exception.getMessage());
        } catch (Exception exception) {
            log.error("知识问答流式请求失败", exception);
            sendError(emitter, fallbackMessage);
        }
    }

    private Map<String, Object> contentEvent(String type, String content) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", type);
        event.put("content", content == null ? "" : content);
        return event;
    }

    private void sendError(SseEmitter emitter, String message) {
        try {
            sseEmitterSupport.send(emitter, "error", Map.of("type", "error", "message", message));
        } catch (RuntimeException exception) {
            log.warn("推送错误事件失败", exception);
        } finally {
            emitter.complete();
        }
    }

    private List<KnowledgeSource> toSources(List<RetrievalResult> results) {
        return results.stream()
                .map(result -> new KnowledgeSource(result.knowledgeBaseName(), result.sourceName(), result.content()))
                .toList();
    }
}
