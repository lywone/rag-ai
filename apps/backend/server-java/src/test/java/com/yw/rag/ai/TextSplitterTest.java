/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextSplitterTest {

    @Test
    void characterSplitterHonoursOverlap() {
        List<String> chunks = TextSplitter.character("abcdefghij", 4, 2);

        assertThat(chunks).containsExactly("abcd", "cdef", "efgh", "ghij");
    }

    @Test
    void recursiveSplitterPrefersParagraphBoundary() {
        String text = "第一段内容。\n\n第二段内容。\n\n第三段内容。";

        List<String> chunks = TextSplitter.recursive(text, 8, 0);

        assertThat(chunks).isNotEmpty();
        assertThat(String.join("", chunks)).isEqualTo(text);
        assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(10));
    }

    @Test
    void markdownSplitterSplitsByHeading() {
        String text = "# 标题一\n内容是甲。\n## 标题二\n内容是乙。";

        List<String> chunks = TextSplitter.markdown(text, 100, 0);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(0)).contains("# 标题一");
        assertThat(chunks.get(1)).contains("## 标题二");
    }

    @Test
    void markdownSplitterFallsBackToRecursiveForLongSection() {
        String text = "# 标题\n" + "内容".repeat(60);

        List<String> chunks = TextSplitter.markdown(text, 30, 0);

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(30));
    }
}
