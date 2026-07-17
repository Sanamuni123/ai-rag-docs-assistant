package com.sanamuni.ragqa.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BoundedTopKHeapTest {

    private ScoredChunk scored(String id, double score) {
        return new ScoredChunk(new DocumentChunk(id, "repo", "file", "heading", "text"), score);
    }

    @Test
    void keepsOnlyTheHighestScoringKCandidates() {
        BoundedTopKHeap heap = new BoundedTopKHeap(2);
        heap.offer(scored("a", 0.1));
        heap.offer(scored("b", 0.9));
        heap.offer(scored("c", 0.5));
        heap.offer(scored("d", 0.3));

        List<ScoredChunk> result = heap.drainSortedDescending();

        assertThat(result).extracting(sc -> sc.chunk().id()).containsExactly("b", "c");
    }

    @Test
    void zeroCapacityHeapDrainsEmpty() {
        BoundedTopKHeap heap = new BoundedTopKHeap(0);
        heap.offer(scored("a", 1.0));

        assertThat(heap.drainSortedDescending()).isEmpty();
    }

    @Test
    void fewerCandidatesThanCapacityReturnsAllSorted() {
        BoundedTopKHeap heap = new BoundedTopKHeap(5);
        heap.offer(scored("low", 0.2));
        heap.offer(scored("high", 0.8));

        List<ScoredChunk> result = heap.drainSortedDescending();

        assertThat(result).extracting(sc -> sc.chunk().id()).containsExactly("high", "low");
    }
}
