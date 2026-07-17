package com.sanamuni.ragqa.chunk;

import com.sanamuni.ragqa.core.DocumentChunk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Extracts {@code /** ... *&#47;} Javadoc blocks paired with the class/method signature they document. */
public final class JavadocChunker {

    private static final Pattern JAVADOC_PATTERN = Pattern.compile(
            "/\\*\\*(.*?)\\*/\\s*\\n\\s*([^\\n{]+)", Pattern.DOTALL);

    public static List<DocumentChunk> chunk(String repoName, String filePath, String content) {
        List<DocumentChunk> chunks = new ArrayList<>();
        Matcher matcher = JAVADOC_PATTERN.matcher(content);
        while (matcher.find()) {
            String comment = cleanJavadoc(matcher.group(1));
            String signature = matcher.group(2).trim();
            if (!comment.isBlank()) {
                String text = signature + "\n" + comment;
                chunks.add(new DocumentChunk(UUID.randomUUID().toString(), repoName, filePath, signature, text));
            }
        }
        return chunks;
    }

    private static String cleanJavadoc(String raw) {
        return Arrays.stream(raw.split("\n"))
                .map(line -> line.trim().replaceFirst("^\\*\\s?", ""))
                .collect(Collectors.joining("\n"))
                .trim();
    }

    private JavadocChunker() {
    }
}
