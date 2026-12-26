/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yw.rag.common.AppException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

class LocalFileStorageTest {

    private final LocalFileStorage storage = new LocalFileStorage();

    @Test
    void savesFileWithGeneratedName(@TempDir Path tempDir) {
        MockMultipartFile upload = new MockMultipartFile(
                "file", "成绩资料.md", "text/markdown", "# 成绩".getBytes(StandardCharsets.UTF_8));

        LocalFileStorage.StoredFile stored = storage.save(tempDir, upload, ".md", 1024);

        assertThat(stored.size()).isPositive();
        assertThat(stored.path().getFileName().toString()).endsWith(".md");
        assertThat(Files.exists(stored.path())).isTrue();
    }

    @Test
    void rejectsOversizedFile(@TempDir Path tempDir) {
        MockMultipartFile upload = new MockMultipartFile("file", "big.txt", "text/plain", new byte[2048]);

        assertThatThrownBy(() -> storage.save(tempDir, upload, ".txt", 1024))
                .isInstanceOf(AppException.BadRequest.class)
                .hasMessage("文档大小不能超过 50 MB");
    }

    @Test
    void deleteIsIdempotent(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("missing.txt");

        storage.delete(file.toString());

        assertThat(Files.exists(file)).isFalse();
    }
}
