/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yw.rag.common.ChunkStrategy;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentProcessorTest {

    private final DocumentProcessor processor = new DocumentProcessor(null);

    @Test
    void textFileProducesChunksWithMetadata(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("成绩资料.md");
        Files.writeString(file, "# 成绩\n学生姓名: lyy\n成绩: 100", StandardCharsets.UTF_8);

        List<DocumentChunkDraft> drafts = processor.createChunks(
                file, "成绩资料.md", "text/markdown", ChunkStrategy.HEADING, 1000, 100);

        assertThat(drafts).isNotEmpty();
        DocumentChunkDraft draft = drafts.getFirst();
        assertThat(draft.content()).contains("学生姓名: lyy");
        assertThat(draft.metadata())
                .containsEntry("contentType", "text")
                .containsEntry("loader", "text")
                .containsEntry("strategy", "heading")
                .containsEntry("chunkNo", 0)
                .containsEntry("sourceName", "成绩资料.md")
                .containsEntry("sectionNo", 1);
    }

    @Test
    void csvFileWithIntelligentStrategyKeepsRowNumber(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("students.csv");
        Files.writeString(file, "姓名,成绩\nlyy,100\n小明,90", StandardCharsets.UTF_8);

        List<DocumentChunkDraft> drafts = processor.createChunks(
                file, "students.csv", "text/csv", ChunkStrategy.INTELLIGENT, 1000, 100);

        assertThat(drafts).hasSize(2);
        assertThat(drafts.getFirst().content()).isEqualTo("姓名: lyy | 成绩: 100");
        assertThat(drafts.getFirst().metadata()).containsEntry("rowNumber", 2);
        assertThat(drafts.get(1).metadata()).containsEntry("rowNumber", 3);
    }

    @Test
    void unsupportedExtensionIsRejected(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("archive.zip");
        Files.write(file, new byte[] {1, 2, 3});

        assertThatThrownBy(() -> processor.createChunks(
                        file, "archive.zip", "application/zip", ChunkStrategy.INTELLIGENT, 1000, 100))
                .isInstanceOf(AiEngineException.class)
                .hasMessage("暂不支持该文件格式，请上传 PDF、图片、Excel、Word 或 Markdown 文件");
    }

    @Test
    void blankFileIsRejected(@TempDir Path tempDir) throws IOException {
        Path file = tempDir.resolve("blank.txt");
        Files.writeString(file, "   \n  ", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> processor.createChunks(
                        file, "blank.txt", "text/plain", ChunkStrategy.INTELLIGENT, 1000, 100))
                .isInstanceOf(AiEngineException.class)
                .hasMessage("文档没有可处理的文本内容");
    }
}
