/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

/**
 * 对话引擎需要的资料来源视图，避免 AI 层依赖 Web 层 DTO。
 */
public record KnowledgeSource(String knowledgeBaseName, String sourceName, String content) {}
