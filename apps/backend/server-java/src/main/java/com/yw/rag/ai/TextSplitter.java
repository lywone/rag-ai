/*
 *   Copyright (c) 2026 LYY
 *   All rights reserved.
 */

package com.yw.rag.ai;

import java.util.ArrayList;
import java.util.List;

/**
 * 复刻 LangChain 的 CharacterTextSplitter、RecursiveCharacterTextSplitter 与 MarkdownTextSplitter 行为。
 */
public final class TextSplitter {

    public static final List<String> DEFAULT_SEPARATORS = List.of("\n\n", "\n", "。", "！", "？", "；", "，", " ", "");

    private TextSplitter() {}

    public static List<String> character(String text, int chunkSize, int chunkOverlap) {
        List<String> pieces = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return pieces;
        }
        int step = Math.max(1, chunkSize - chunkOverlap);
        for (int start = 0; start < text.length(); start += step) {
            int end = Math.min(text.length(), start + chunkSize);
            pieces.add(text.substring(start, end));
            if (end >= text.length()) {
                break;
            }
        }
        return pieces;
    }

    public static List<String> recursive(String text, int chunkSize, int chunkOverlap) {
        return merge(atomicUnits(text, chunkSize, DEFAULT_SEPARATORS, 0), chunkSize, chunkOverlap);
    }

    public static List<String> markdown(String text, int chunkSize, int chunkOverlap) {
        List<String> sections = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            boolean heading = line.matches("^#{1,6}\\s.*");
            if (heading && !current.isEmpty()) {
                sections.add(current.toString());
                current.setLength(0);
            }
            current.append(line).append('\n');
        }
        if (!current.isEmpty()) {
            sections.add(current.toString());
        }

        List<String> pieces = new ArrayList<>();
        for (String section : sections) {
            String trimmed = section.strip();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() <= chunkSize) {
                pieces.add(trimmed);
            } else {
                pieces.addAll(recursive(trimmed, chunkSize, chunkOverlap));
            }
        }
        return pieces;
    }

    private static List<String> atomicUnits(String text, int chunkSize, List<String> separators, int index) {
        List<String> units = new ArrayList<>();
        if (text.isEmpty()) {
            return units;
        }
        if (text.length() <= chunkSize || index >= separators.size()) {
            if (text.length() <= chunkSize) {
                units.add(text);
            } else {
                units.addAll(character(text, chunkSize, 0));
            }
            return units;
        }
        String separator = separators.get(index);
        if (separator.isEmpty()) {
            units.addAll(character(text, chunkSize, 0));
            return units;
        }
        for (String part : splitKeepingSeparator(text, separator)) {
            if (part.isEmpty()) {
                continue;
            }
            if (part.length() <= chunkSize) {
                units.add(part);
            } else {
                units.addAll(atomicUnits(part, chunkSize, separators, index + 1));
            }
        }
        return units;
    }

    private static List<String> splitKeepingSeparator(String text, String separator) {
        List<String> parts = new ArrayList<>();
        int start = 0;
        int position;
        while ((position = text.indexOf(separator, start)) >= 0) {
            int end = position + separator.length();
            parts.add(text.substring(start, end));
            start = end;
        }
        if (start < text.length()) {
            parts.add(text.substring(start));
        }
        return parts;
    }

    private static List<String> merge(List<String> units, int chunkSize, int chunkOverlap) {
        List<String> chunks = new ArrayList<>();
        List<String> current = new ArrayList<>();
        int total = 0;
        for (String unit : units) {
            if (!current.isEmpty() && total + unit.length() > chunkSize) {
                chunks.add(String.join("", current));
                while (total > chunkOverlap && !current.isEmpty()) {
                    total -= current.removeFirst().length();
                }
            }
            current.add(unit);
            total += unit.length();
        }
        if (!current.isEmpty()) {
            chunks.add(String.join("", current));
        }
        return chunks;
    }
}
