/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

import com.yw.rag.common.ChunkStrategy;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.springframework.stereotype.Component;

/**
 * 对应 FastAPI 侧 DocumentProcessor：按扩展名加载文档，再按策略切片并生成元数据。
 */
@Component
@RequiredArgsConstructor
public class DocumentProcessor {

    private static final Set<String> IMAGE_EXTENSIONS = Set.of(".jpeg", ".jpg", ".png", ".webp");
    private static final Set<String> TEXT_EXTENSIONS = Set.of(".md", ".markdown", ".txt");
    private static final Set<String> EXCEL_EXTENSIONS = Set.of(".xlsx", ".xls");

    private final ImageUnderstandingEngine imageUnderstandingEngine;

    public List<DocumentChunkDraft> createChunks(
            Path filePath,
            String fileName,
            String mimeType,
            ChunkStrategy strategy,
            int chunkSize,
            int chunkOverlap) {
        String extension = extensionOf(fileName);
        if (IMAGE_EXTENSIONS.contains(extension)) {
            byte[] content;
            try {
                content = Files.readAllBytes(filePath);
            } catch (IOException exception) {
                throw new AiEngineException("文档加载失败，请检查文件内容是否完整", exception);
            }
            String understood = imageUnderstandingEngine.understand(content, imageMimeType(mimeType, extension), fileName);
            List<SourceDocument> documents =
                    List.of(new SourceDocument(understood, Map.of("sourceName", fileName)));
            return split(documents, "image", fileName, extension, strategy, chunkSize, chunkOverlap);
        }

        Loaded loaded;
        try {
            loaded = load(filePath, extension);
        } catch (AiEngineException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new AiEngineException("文档加载失败，请检查文件内容是否完整", exception);
        }
        return split(loaded.documents(), loaded.loader(), fileName, extension, strategy, chunkSize, chunkOverlap);
    }

    private Loaded load(Path filePath, String extension) throws IOException {
        if (TEXT_EXTENSIONS.contains(extension)) {
            String text = decode(Files.readAllBytes(filePath));
            return new Loaded(single(text, Map.of("source", filePath.toString())), "text");
        }
        if (".csv".equals(extension)) {
            return new Loaded(csvDocuments(decode(Files.readAllBytes(filePath))), "csv");
        }
        if (".docx".equals(extension)) {
            return new Loaded(docxDocuments(filePath), "docx");
        }
        if (".pdf".equals(extension)) {
            return new Loaded(pdfDocuments(filePath), "pdf");
        }
        if (EXCEL_EXTENSIONS.contains(extension)) {
            return new Loaded(excelDocuments(filePath, extension), "excel");
        }
        throw new AiEngineException("暂不支持该文件格式，请上传 PDF、图片、Excel、Word 或 Markdown 文件");
    }

    private List<SourceDocument> single(String text, Map<String, Object> metadata) {
        return List.of(new SourceDocument(text, metadata));
    }

    private List<SourceDocument> csvDocuments(String content) {
        List<SourceDocument> documents = new ArrayList<>();
        List<List<String>> rows = parseCsv(content);
        if (rows.isEmpty()) {
            return documents;
        }
        List<String> headers = rows.getFirst();
        for (int index = 1; index < rows.size(); index++) {
            List<String> row = rows.get(index);
            List<String> fields = new ArrayList<>();
            for (int column = 0; column < row.size(); column++) {
                String value = row.get(column).strip();
                if (value.isEmpty()) {
                    continue;
                }
                String header = column < headers.size() && !headers.get(column).isBlank()
                        ? headers.get(column).strip()
                        : "列" + (column + 1);
                fields.add(header + ": " + value);
            }
            if (fields.isEmpty()) {
                continue;
            }
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("rowNumber", index + 1);
            metadata.put("source", "csv");
            documents.add(new SourceDocument(String.join(" | ", fields), metadata));
        }
        return documents;
    }

    private List<SourceDocument> docxDocuments(Path filePath) throws IOException {
        StringBuilder builder = new StringBuilder();
        try (InputStream inputStream = Files.newInputStream(filePath);
                XWPFDocument document = new XWPFDocument(inputStream)) {
            document.getParagraphs().forEach(paragraph -> {
                String text = paragraph.getText();
                if (text != null && !text.isBlank()) {
                    builder.append(text.strip()).append('\n');
                }
            });
            for (XWPFTable table : document.getTables()) {
                table.getRows().forEach(row -> row.getTableCells().forEach(cell -> {
                    String text = cell.getText();
                    if (text != null && !text.isBlank()) {
                        builder.append(text.strip()).append(" | ");
                    }
                }));
                builder.append('\n');
            }
        }
        return single(builder.toString().strip(), Map.of("source", filePath.toString()));
    }

    private List<SourceDocument> pdfDocuments(Path filePath) throws IOException {
        List<SourceDocument> documents = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(filePath.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = stripper.getText(document);
                if (text != null && !text.isBlank()) {
                    Map<String, Object> metadata = new LinkedHashMap<>();
                    metadata.put("pageNo", page);
                    metadata.put("source", filePath.toString());
                    documents.add(new SourceDocument(text.strip(), metadata));
                }
            }
        }
        return documents;
    }

    private List<SourceDocument> excelDocuments(Path filePath, String extension) throws IOException {
        List<SourceDocument> documents = new ArrayList<>();
        try (InputStream inputStream = Files.newInputStream(filePath);
                Workbook workbook =
                        ".xlsx".equals(extension) ? new XSSFWorkbook(inputStream) : new HSSFWorkbook(inputStream)) {
            DataFormatter formatter = new DataFormatter();
            for (Sheet sheet : workbook) {
                List<List<String>> rows = new ArrayList<>();
                for (Row row : sheet) {
                    List<String> values = new ArrayList<>();
                    for (int column = 0; column < row.getLastCellNum(); column++) {
                        Cell cell = row.getCell(column);
                        values.add(cell == null ? "" : formatter.formatCellValue(cell).strip());
                    }
                    rows.add(values);
                }
                documents.addAll(sheetDocuments(sheet.getSheetName(), rows, filePath));
            }
        }
        return documents;
    }

    private List<SourceDocument> sheetDocuments(String sheetName, List<List<String>> rows, Path filePath) {
        List<SourceDocument> documents = new ArrayList<>();
        int firstRow = -1;
        for (int index = 0; index < rows.size(); index++) {
            if (rows.get(index).stream().anyMatch(value -> !value.isBlank())) {
                firstRow = index;
                break;
            }
        }
        if (firstRow < 0) {
            return documents;
        }
        List<String> headers = new ArrayList<>();
        List<String> headerRow = rows.get(firstRow);
        for (int column = 0; column < headerRow.size(); column++) {
            String header = headerRow.get(column).strip();
            headers.add(header.isEmpty() ? "列" + (column + 1) : header);
        }
        for (int index = firstRow + 1; index < rows.size(); index++) {
            List<String> values = rows.get(index);
            List<String> fields = new ArrayList<>();
            for (int column = 0; column < values.size(); column++) {
                String value = values.get(column).strip();
                if (value.isEmpty()) {
                    continue;
                }
                String header = column < headers.size() ? headers.get(column) : "列" + (column + 1);
                fields.add(header + ": " + value);
            }
            if (fields.isEmpty()) {
                continue;
            }
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put("rowNumber", index + 1);
            metadata.put("sheetName", sheetName);
            metadata.put("source", filePath.toString());
            documents.add(new SourceDocument(String.join(" | ", fields), metadata));
        }
        return documents;
    }

    private List<DocumentChunkDraft> split(
            List<SourceDocument> documents,
            String loader,
            String fileName,
            String extension,
            ChunkStrategy strategy,
            int chunkSize,
            int chunkOverlap) {
        List<SourceDocument> sources = strategy == ChunkStrategy.PAGE ? toPageDocuments(documents) : documents;
        List<DocumentChunkDraft> drafts = new ArrayList<>();
        int chunkNo = 0;
        for (SourceDocument source : sources) {
            String text = source.text().strip();
            if (text.isEmpty()) {
                continue;
            }
            for (String piece : splitText(text, strategy, extension, chunkSize, chunkOverlap)) {
                String content = piece.strip();
                if (content.isEmpty()) {
                    continue;
                }
                Map<String, Object> metadata = new LinkedHashMap<>();
                metadata.put("contentType", "text");
                metadata.put("loader", loader);
                metadata.put("strategy", strategy.getValue());
                metadata.put("chunkNo", chunkNo);
                metadata.put("sourceName", fileName);
                metadata.putAll(structuralMetadata(source.metadata(), loader, strategy, chunkNo));
                if (strategy == ChunkStrategy.HEADING) {
                    metadata.put("sectionNo", chunkNo + 1);
                }
                drafts.add(new DocumentChunkDraft(content, metadata));
                chunkNo++;
            }
        }
        if (drafts.isEmpty()) {
            throw new AiEngineException("image".equals(loader) ? "图片文档没有可处理的文本内容" : "文档没有可处理的文本内容");
        }
        return drafts;
    }

    private List<String> splitText(
            String text, ChunkStrategy strategy, String extension, int chunkSize, int chunkOverlap) {
        if (strategy == ChunkStrategy.LENGTH) {
            return TextSplitter.character(text, chunkSize, chunkOverlap);
        }
        boolean markdown = strategy == ChunkStrategy.HEADING
                || (strategy == ChunkStrategy.INTELLIGENT && (".md".equals(extension) || ".markdown".equals(extension)));
        if (markdown) {
            return TextSplitter.markdown(text, chunkSize, chunkOverlap);
        }
        return TextSplitter.recursive(text, chunkSize, chunkOverlap);
    }

    private List<SourceDocument> toPageDocuments(List<SourceDocument> documents) {
        List<SourceDocument> pages = new ArrayList<>();
        for (int documentIndex = 0; documentIndex < documents.size(); documentIndex++) {
            SourceDocument document = documents.get(documentIndex);
            String[] contents = document.text().split("\f", -1);
            for (int pageIndex = 0; pageIndex < contents.length; pageIndex++) {
                String content = contents[pageIndex];
                if (content == null || content.isBlank()) {
                    continue;
                }
                Map<String, Object> metadata = new LinkedHashMap<>(document.metadata());
                metadata.put("pageNo", pageNumber(document.metadata(), documentIndex + pageIndex));
                pages.add(new SourceDocument(content.strip(), metadata));
            }
        }
        return pages;
    }

    private Map<String, Object> structuralMetadata(
            Map<String, Object> metadata, String loader, ChunkStrategy strategy, int fallback) {
        Map<String, Object> structural = new LinkedHashMap<>();
        if ("excel".equals(loader) && strategy == ChunkStrategy.INTELLIGENT) {
            structural.put("rowNumber", metadata.get("rowNumber"));
            structural.put("sheetName", metadata.get("sheetName"));
            return structural;
        }
        if ("csv".equals(loader) && strategy == ChunkStrategy.INTELLIGENT) {
            structural.put("rowNumber", metadata.get("rowNumber"));
            return structural;
        }
        if (strategy == ChunkStrategy.PAGE || ("pdf".equals(loader) && strategy == ChunkStrategy.INTELLIGENT)) {
            structural.put("pageNo", pageNumber(metadata, fallback));
        }
        return structural;
    }

    private int pageNumber(Map<String, Object> metadata, int fallback) {
        Object pageNo = metadata.get("pageNo");
        if (pageNo instanceof Number number) {
            return number.intValue();
        }
        Object page = metadata.get("page");
        if (page instanceof Number number) {
            return number.intValue() + 1;
        }
        return fallback + 1;
    }

    private List<List<String>> parseCsv(String content) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < content.length(); index++) {
            char character = content.charAt(index);
            if (quoted) {
                if (character == '"') {
                    if (index + 1 < content.length() && content.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(character);
                }
            } else if (character == '"') {
                quoted = true;
            } else if (character == ',') {
                row.add(field.toString());
                field.setLength(0);
            } else if (character == '\n') {
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else if (character != '\r') {
                field.append(character);
            }
        }
        if (!field.isEmpty() || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    private String decode(byte[] bytes) {
        try {
            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (Exception exception) {
            return new String(bytes, Charset.forName("GB18030"));
        }
    }

    private String imageMimeType(String mimeType, String extension) {
        if (mimeType != null && mimeType.startsWith("image/")) {
            return mimeType;
        }
        return "image/" + extension.substring(1);
    }

    private String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot).toLowerCase();
    }

    private record SourceDocument(String text, Map<String, Object> metadata) {}

    private record Loaded(List<SourceDocument> documents, String loader) {}
}
