package com.cgi.opspilot.platform.knowledge;

import java.util.ArrayList;
import java.util.List;

final class TextChunker {

    private TextChunker() {
    }

    static List<String> chunk(String text, int maxChars) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String paragraph : text.replace("\r\n", "\n").split("\n\\s*\n")) {
            String p = paragraph.strip();
            if (p.isEmpty()) {
                continue;
            }
            if (p.length() > maxChars) {
                flush(chunks, current);
                for (int i = 0; i < p.length(); i += maxChars) {
                    chunks.add(p.substring(i, Math.min(p.length(), i + maxChars)));
                }
                continue;
            }
            if (current.length() > 0 && current.length() + p.length() + 2 > maxChars) {
                flush(chunks, current);
            }
            if (current.length() > 0) {
                current.append("\n\n");
            }
            current.append(p);
        }
        flush(chunks, current);
        return chunks;
    }

    private static void flush(List<String> chunks, StringBuilder current) {
        if (current.length() > 0) {
            chunks.add(current.toString());
            current.setLength(0);
        }
    }
}