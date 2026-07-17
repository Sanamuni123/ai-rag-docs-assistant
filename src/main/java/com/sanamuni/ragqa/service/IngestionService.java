package com.sanamuni.ragqa.service;

import com.sanamuni.ragqa.api.dto.IngestResponse;
import com.sanamuni.ragqa.chunk.JavadocChunker;
import com.sanamuni.ragqa.chunk.ReadmeChunker;
import com.sanamuni.ragqa.core.DocumentChunk;
import com.sanamuni.ragqa.core.EmbeddedChunk;
import com.sanamuni.ragqa.core.VectorIndex;
import com.sanamuni.ragqa.gateway.EmbeddingGateway;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Service
public class IngestionService {

    private static final String DOCUMENT_INPUT_TYPE = "document";

    private final EmbeddingGateway embeddingGateway;
    private final VectorIndex vectorIndex;
    private final VectorIndexStore vectorIndexStore;

    public IngestionService(EmbeddingGateway embeddingGateway, VectorIndex vectorIndex, VectorIndexStore vectorIndexStore) {
        this.embeddingGateway = embeddingGateway;
        this.vectorIndex = vectorIndex;
        this.vectorIndexStore = vectorIndexStore;
    }

    @PostConstruct
    void loadPersistedIndex() {
        List<EmbeddedChunk> persisted = vectorIndexStore.loadIfPresent();
        if (!persisted.isEmpty()) {
            vectorIndex.replaceAll(persisted);
        }
    }

    public IngestResponse ingest(List<String> repoPaths) {
        List<DocumentChunk> allChunks = new ArrayList<>();
        for (String repoPath : repoPaths) {
            allChunks.addAll(scanRepo(Path.of(repoPath)));
        }

        List<String> texts = allChunks.stream().map(DocumentChunk::text).toList();
        List<double[]> vectors = texts.isEmpty() ? List.of() : embeddingGateway.embed(texts, DOCUMENT_INPUT_TYPE);

        List<EmbeddedChunk> embeddedChunks = new ArrayList<>(allChunks.size());
        for (int i = 0; i < allChunks.size(); i++) {
            embeddedChunks.add(new EmbeddedChunk(allChunks.get(i), vectors.get(i)));
        }

        vectorIndex.replaceAll(embeddedChunks);
        vectorIndexStore.save(embeddedChunks);

        return new IngestResponse(repoPaths.size(), embeddedChunks.size());
    }

    private List<DocumentChunk> scanRepo(Path repoDir) {
        String repoName = repoDir.getFileName().toString();
        List<DocumentChunk> chunks = new ArrayList<>();

        Path readme = repoDir.resolve("README.md");
        if (Files.isRegularFile(readme)) {
            chunks.addAll(ReadmeChunker.chunk(repoName, "README.md", readString(readme)));
        }

        Path srcMain = repoDir.resolve("src").resolve("main");
        if (Files.isDirectory(srcMain)) {
            try (Stream<Path> paths = Files.walk(srcMain)) {
                for (Path javaFile : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String relativePath = repoDir.relativize(javaFile).toString();
                    chunks.addAll(JavadocChunker.chunk(repoName, relativePath, readString(javaFile)));
                }
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to walk " + srcMain, e);
            }
        }

        return chunks;
    }

    private String readString(Path path) {
        try {
            return Files.readString(path);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + path, e);
        }
    }
}
