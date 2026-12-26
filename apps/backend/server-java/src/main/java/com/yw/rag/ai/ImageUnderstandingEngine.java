/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

import com.yw.rag.config.AppProperties;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Component;
import org.springframework.util.MimeTypeUtils;

@Component
@RequiredArgsConstructor
public class ImageUnderstandingEngine {

    public static final String SYSTEM_PROMPT =
            """
            你是YW知识库的图片文档解析器。
            请识别图片中的文字、表格和关键信息，并整理成适合知识库检索的纯文本或 Markdown。
            保留原始语义和表格结构，不要添加图片中不存在的内容，不要输出解释、前言或结论。""";

    private final ChatModel chatModel;
    private final AppProperties appProperties;

    public String understand(byte[] content, String mimeType, String fileName) {
        if (!appProperties.ai().configured()) {
            throw new AiEngineException("未配置 OPENAI_API_KEY，无法完成图片内容理解");
        }
        Media media = Media.builder()
                .mimeType(MimeTypeUtils.parseMimeType(mimeType))
                .data(new ByteArrayResource(content))
                .build();
        UserMessage userMessage = UserMessage.builder()
                .text("请解析图片文件“" + fileName + "”，直接返回可切片的文档内容。")
                .media(media)
                .build();
        List<Message> messages = List.of(new SystemMessage(SYSTEM_PROMPT), userMessage);
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(appProperties.ai().visionModel())
                .temperature(0.0)
                .build();

        ChatResponse response;
        try {
            response = chatModel.call(new Prompt(messages, options));
        } catch (Exception exception) {
            throw new AiEngineException("图片理解服务请求失败", exception);
        }
        String text = response == null || response.getResult() == null
                        || response.getResult().getOutput() == null
                ? ""
                : String.valueOf(response.getResult().getOutput().getText()).strip();
        if (text.isEmpty()) {
            throw new AiEngineException("图片理解模型返回了空内容");
        }
        return text;
    }
}
