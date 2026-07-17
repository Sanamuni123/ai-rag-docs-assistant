package com.sanamuni.ragqa.core;

public record DocumentChunk(String id, String sourceRepo, String sourceFile, String heading, String text) {
}
