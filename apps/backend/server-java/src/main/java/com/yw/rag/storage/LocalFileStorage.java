/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.storage;

import com.yw.rag.common.AppException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

@Slf4j
@Component
public class LocalFileStorage {

    public record StoredFile(Path path, int size) {}

    public StoredFile save(Path root, MultipartFile upload, String suffix, long maxSizeBytes) {
        try {
            Files.createDirectories(root);
            Path destination = root.resolve(UUID.randomUUID() + suffix);
            long size = 0;
            try (InputStream inputStream = upload.getInputStream()) {
                byte[] buffer = new byte[1024 * 1024];
                int read;
                try (var output = Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW)) {
                    while ((read = inputStream.read(buffer)) > 0) {
                        size += read;
                        if (size > maxSizeBytes) {
                            throw new AppException.BadRequest("文档大小不能超过 50 MB");
                        }
                        output.write(buffer, 0, read);
                    }
                }
            } catch (RuntimeException exception) {
                Files.deleteIfExists(destination);
                throw exception;
            } catch (IOException exception) {
                Files.deleteIfExists(destination);
                throw new AppException.InternalServer("文档上传失败");
            }
            return new StoredFile(destination, (int) size);
        } catch (IOException exception) {
            throw new AppException.InternalServer("文档上传失败");
        }
    }

    public void delete(String path) {
        try {
            Files.deleteIfExists(Path.of(path));
        } catch (IOException exception) {
            log.warn("删除本地文件失败: {}", path, exception);
        }
    }
}
