package com.sanamuni.ragqa.service;

import com.sanamuni.ragqa.api.dto.QueryResponse;
import com.sanamuni.ragqa.api.dto.SourceCitation;
import com.sanamuni.ragqa.core.ScoredChunk;
import com.sanamuni.ragqa.core.VectorIndex;
import com.sanamuni.ragqa.gateway.ClaudeGateway;
import com.sanamuni.ragqa.gateway.EmbeddingGateway;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RagQaService {

    private static final String QUERY_INPUT_TYPE = "query";

    private final EmbeddingGateway embeddingGateway;
    private final VectorIndex vectorIndex;
    private final ClaudeGateway claudeGateway;

    public RagQaService(EmbeddingGateway embeddingGateway, VectorIndex vectorIndex, ClaudeGateway claudeGateway) {
        this.embeddingGateway = embeddingGateway;
        this.vectorIndex = vectorIndex;
        this.claudeGateway = claudeGateway;
    }

    public QueryResponse answer(String question, int topK) {
        if (vectorIndex.size() == 0) {
            throw new IllegalStateException("The vector index is empty — call POST /api/v1/ingest first");
        }

        double[] queryVector = embeddingGateway.embed(List.of(question), QUERY_INPUT_TYPE).get(0);
        List<ScoredChunk> topChunks = vectorIndex.topK(queryVector, topK);

        String context = buildContext(topChunks);
        String answer = claudeGateway.generateAnswer(context, question);

        List<SourceCitation> citations = topChunks.stream()
                .map(sc -> new SourceCitation(sc.chunk().sourceRepo(), sc.chunk().sourceFile(), sc.chunk().heading(), sc.score()))
                .toList();

        return new QueryResponse(answer, citations);
    }

    private String buildContext(List<ScoredChunk> topChunks) {
        StringBuilder context = new StringBuilder();
        for (ScoredChunk sc : topChunks) {
            context.append("### ").append(sc.chunk().sourceRepo()).append(" — ").append(sc.chunk().heading())
                    .append(" (").append(sc.chunk().sourceFile()).append(")\n")
                    .append(sc.chunk().text())
                    .append("\n\n");
        }
        return context.toString();
    }
}
