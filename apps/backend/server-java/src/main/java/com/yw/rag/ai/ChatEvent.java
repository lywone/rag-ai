/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

public record ChatEvent(String type, String content, Integer inputTokens, Integer outputTokens) {

    public static ChatEvent reasoning(String content) {
        return new ChatEvent("reasoning", content, null, null);
    }

    public static ChatEvent answer(String content) {
        return new ChatEvent("answer", content, null, null);
    }

    public static ChatEvent usage(Integer inputTokens, Integer outputTokens) {
        return new ChatEvent("usage", null, inputTokens, outputTokens);
    }
}
