package com.sanamuni.ragqa.service;

import com.sanamuni.ragqa.api.dto.QueryResponse;
import com.sanamuni.ragqa.core.DocumentChunk;
import com.sanamuni.ragqa.core.EmbeddedChunk;
import com.sanamuni.ragqa.core.VectorIndex;
import com.sanamuni.ragqa.gateway.ClaudeGateway;
import com.sanamuni.ragqa.gateway.EmbeddingGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RagQaServiceTest {

    private EmbeddingGateway embeddingGateway;
    private VectorIndex vectorIndex;
    private ClaudeGateway claudeGateway;
    private RagQaService service;

    @BeforeEach
    void setUp() {
        embeddingGateway = mock(EmbeddingGateway.class);
        vectorIndex = new VectorIndex();
        claudeGateway = mock(ClaudeGateway.class);
        service = new RagQaService(embeddingGateway, vectorIndex, claudeGateway);
    }

    @Test
    void answerThrowsWhenIndexIsEmpty() {
        assertThatThrownBy(() -> service.answer("why?", 3))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ingest");
    }

    @Test
    void answerRetrievesTopKAndPassesContextToClaude() {
        vectorIndex.replaceAll(List.of(
                new EmbeddedChunk(
                        new DocumentChunk("1", "distributed-autocomplete", "README.md", "Sharding strategy",
                                "Uses prefix-range partitioning instead of consistent hashing."),
                        new double[]{1, 0}),
                new EmbeddedChunk(
                        new DocumentChunk("2", "distributed-cache", "README.md", "Sharding strategy",
                                "Uses consistent hashing with virtual nodes."),
                        new double[]{0, 1})));

        when(embeddingGateway.embed(List.of("why prefix sharding?"), "query"))
                .thenReturn(List.of(new double[]{1, 0}));
        when(claudeGateway.generateAnswer(anyString(), anyString())).thenReturn("Because range queries.");

        QueryResponse response = service.answer("why prefix sharding?", 1);

        assertThat(response.answer()).isEqualTo("Because range queries.");
        assertThat(response.sources()).hasSize(1);
        assertThat(response.sources().get(0).repo()).isEqualTo("distributed-autocomplete");

        verify(claudeGateway).generateAnswer(
                org.mockito.ArgumentMatchers.contains("prefix-range partitioning"),
                org.mockito.ArgumentMatchers.eq("why prefix sharding?"));
    }
}
