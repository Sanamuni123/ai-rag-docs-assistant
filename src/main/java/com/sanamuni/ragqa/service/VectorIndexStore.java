package com.sanamuni.ragqa.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanamuni.ragqa.core.EmbeddedChunk;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** Persists the embedded-chunk list to a local JSON file so a restart doesn't require re-embedding (re-embedding costs money). */
@Component
public class VectorIndexStore {

    private final ObjectMapper objectMapper;
    private final File indexFile;

    public VectorIndexStore(ObjectMapper objectMapper, @Value("${rag.index-file}") String indexFilePath) {
        this.objectMapper = objectMapper;
        this.indexFile = new File(indexFilePath);
    }

    public void save(List<EmbeddedChunk> chunks) {
        try {
            File parent = indexFile.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            objectMapper.writeValue(indexFile, chunks);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to persist vector index to " + indexFile, e);
        }
    }

    public List<EmbeddedChunk> loadIfPresent() {
        if (!indexFile.exists()) {
            return List.of();
        }
        try {
            EmbeddedChunk[] chunks = objectMapper.readValue(indexFile, EmbeddedChunk[].class);
            return List.of(chunks);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load vector index from " + indexFile, e);
        }
    }
}
