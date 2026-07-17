package com.sanamuni.ragqa.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VectorIndexTest {

    private DocumentChunk chunk(String id) {
        return new DocumentChunk(id, "repo", "file", "heading", "text-" + id);
    }

    @Test
    void topKReturnsHighestScoringItemsInDescendingOrder() {
        VectorIndex index = new VectorIndex();
        index.replaceAll(List.of(
                new EmbeddedChunk(chunk("low"), new double[]{1, 0}),
                new EmbeddedChunk(chunk("high"), new double[]{1, 1}),
                new EmbeddedChunk(chunk("mid"), new double[]{2, 1})));

        List<ScoredChunk> results = index.topK(new double[]{1, 1}, 2);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).chunk().id()).isEqualTo("high");
        assertThat(results.get(0).score()).isGreaterThanOrEqualTo(results.get(1).score());
    }

    @Test
    void topKWithKLargerThanIndexSizeReturnsAllItems() {
        VectorIndex index = new VectorIndex();
        index.replaceAll(List.of(new EmbeddedChunk(chunk("only"), new double[]{1, 0})));

        List<ScoredChunk> results = index.topK(new double[]{1, 0}, 5);

        assertThat(results).hasSize(1);
    }

    @Test
    void topKOnEmptyIndexReturnsEmptyList() {
        VectorIndex index = new VectorIndex();
        assertThat(index.topK(new double[]{1, 0}, 3)).isEmpty();
    }
}
