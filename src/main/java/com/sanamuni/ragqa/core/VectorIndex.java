package com.sanamuni.ragqa.core;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Brute-force k-NN over an in-memory list of embedded chunks — no vector database. Fine at this
 * corpus size (tens to low thousands of chunks); see the README for the HNSW/IVF trade-off this
 * defers.
 */
@Component
public class VectorIndex {

    private List<EmbeddedChunk> chunks = new ArrayList<>();

    public void replaceAll(List<EmbeddedChunk> newChunks) {
        this.chunks = new ArrayList<>(newChunks);
    }

    public int size() {
        return chunks.size();
    }

    public List<EmbeddedChunk> all() {
        return List.copyOf(chunks);
    }

    public List<ScoredChunk> topK(double[] queryVector, int k) {
        BoundedTopKHeap heap = new BoundedTopKHeap(k);
        for (EmbeddedChunk ec : chunks) {
            double score = CosineSimilarity.of(queryVector, ec.vector());
            heap.offer(new ScoredChunk(ec.chunk(), score));
        }
        return heap.drainSortedDescending();
    }
}
