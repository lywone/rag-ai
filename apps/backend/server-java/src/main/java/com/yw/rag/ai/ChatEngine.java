/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

import com.yw.rag.config.AppProperties;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
@RequiredArgsConstructor
public class ChatEngine {

    public static final String SYSTEM_PROMPT =
            """
            你是YW知识库的问答助手。
            只能依据提供的知识库资料回答，不得补充资料中不存在的事实。
            如果资料不足以回答，明确说明“根据当前知识库资料无法确定”。
            回答应简洁、准确，不要在回答中添加 [资料1]、[资料2] 之类的方括号引用标记，引用资料会在界面中单独展示。""";

    private static final String CITATION_PATTERN = "\\s*\\[(?:资料\\s*\\d+(?:\\s*[,，]\\s*资料\\s*\\d+)*)\\]\\s*$";

    private final ChatModel chatModel;
    private final AppProperties appProperties;

    public String answer(String question, List<KnowledgeSource> sources) {
        assertConfigured();
        ChatResponse response;
        try {
            response = chatModel.call(prompt(question, sources));
        } catch (Exception exception) {
            throw new AiEngineException("知识问答模型请求失败", exception);
        }
        String answer = stripSourceCitation(textOf(response));
        if (answer.isBlank()) {
            throw new AiEngineException("知识问答模型返回了空结果");
        }
        return answer;
    }

    public Flux<ChatEvent> streamAnswer(String question, List<KnowledgeSource> sources) {
        assertConfigured();
        return Flux.defer(() -> {
                    boolean[] hasAnswer = {false};
                    return chatModel
                            .stream(prompt(question, sources))
                            .concatMap(response -> Flux.fromIterable(toEvents(response, hasAnswer)))
                            .concatWith(Flux.defer(
                                    () -> hasAnswer[0] ? Flux.empty() : Flux.error(new AiEngineException("知识问答模型返回了空结果"))));
                })
                .onErrorMap(this::translateError);
    }

    private List<ChatEvent> toEvents(ChatResponse response, boolean[] hasAnswer) {
        List<ChatEvent> events = new ArrayList<>(3);
        if (response == null || response.getResult() == null) {
            return events;
        }
        if (response.getResult().getOutput() != null) {
            String reasoning = reasoningOf(response);
            if (!reasoning.isEmpty()) {
                events.add(ChatEvent.reasoning(reasoning));
            }
            String content = stripSourceCitation(textOf(response));
            if (!content.isEmpty()) {
                hasAnswer[0] = true;
                events.add(ChatEvent.answer(content));
            }
        }
        Usage usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
        if (usage != null && (usage.getPromptTokens() != null || usage.getCompletionTokens() != null)) {
            events.add(ChatEvent.usage(usage.getPromptTokens(), usage.getCompletionTokens()));
        }
        return events;
    }

    private String reasoningOf(ChatResponse response) {
        Object reasoning = response.getResult().getOutput().getMetadata().get("reasoningContent");
        if (reasoning == null) {
            reasoning = response.getResult().getOutput().getMetadata().get("reasoning_content");
        }
        return reasoning instanceof String value ? value.strip() : "";
    }

    private Prompt prompt(String question, List<KnowledgeSource> sources) {
        List<Message> messages = List.of(new SystemMessage(SYSTEM_PROMPT), new UserMessage(userContent(question, sources)));
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(appProperties.ai().chatModel())
                .temperature(0.0)
                .streamUsage(true)
                .build();
        return new Prompt(messages, options);
    }

    private String userContent(String question, List<KnowledgeSource> sources) {
        String context = "没有检索到可用的知识库资料。";
        if (sources != null && !sources.isEmpty()) {
            StringBuilder builder = new StringBuilder();
            for (int index = 0; index < sources.size(); index++) {
                KnowledgeSource source = sources.get(index);
                if (index > 0) {
                    builder.append("\n\n");
                }
                builder.append("[资料").append(index + 1).append("]\n")
                        .append("知识库：").append(source.knowledgeBaseName()).append('\n')
                        .append("文档：").append(source.sourceName()).append('\n')
                        .append("内容：").append(source.content());
            }
            context = builder.toString();
        }
        return "问题：" + question + "\n\n知识库资料：\n" + context;
    }

    private String textOf(ChatResponse response) {
        if (response == null || response.getResult() == null || response.getResult().getOutput() == null) {
            return "";
        }
        String text = response.getResult().getOutput().getText();
        return text == null ? "" : text.strip();
    }

    private String stripSourceCitation(String text) {
        return text.replaceAll(CITATION_PATTERN, "").strip();
    }

    private void assertConfigured() {
        if (!appProperties.ai().configured()) {
            throw new AiEngineException("未配置 OPENAI_API_KEY，无法完成知识问答");
        }
    }

    private Throwable translateError(Throwable throwable) {
        if (throwable instanceof AiEngineException) {
            return throwable;
        }
        return new AiEngineException("知识问答模型请求失败", throwable);
    }
}
