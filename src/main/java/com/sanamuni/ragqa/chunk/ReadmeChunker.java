package com.sanamuni.ragqa.chunk;

import com.sanamuni.ragqa.core.DocumentChunk;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Splits a README by level-2 (##) headings; each heading plus its body becomes one chunk. */
public final class ReadmeChunker {

    public static List<DocumentChunk> chunk(String repoName, String filePath, String content) {
        List<DocumentChunk> chunks = new ArrayList<>();
        String[] lines = content.split("\n", -1);

        String currentHeading = "Introduction";
        StringBuilder currentBody = new StringBuilder();

        for (String line : lines) {
            if (line.startsWith("## ")) {
                flush(chunks, repoName, filePath, currentHeading, currentBody);
                currentHeading = line.substring(3).trim();
                currentBody = new StringBuilder();
            } else {
                currentBody.append(line).append("\n");
            }
        }
        flush(chunks, repoName, filePath, currentHeading, currentBody);
        return chunks;
    }

    private static void flush(List<DocumentChunk> chunks, String repoName, String filePath,
                               String heading, StringBuilder body) {
        String text = body.toString().trim();
        if (!text.isEmpty()) {
            chunks.add(new DocumentChunk(UUID.randomUUID().toString(), repoName, filePath, heading, text));
        }
    }

    private ReadmeChunker() {
    }
}
