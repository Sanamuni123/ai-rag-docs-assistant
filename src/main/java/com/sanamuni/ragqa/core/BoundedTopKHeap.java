package com.sanamuni.ragqa.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Array-backed min-heap capped at {@code capacity}, holding the current top-k highest-scoring
 * candidates with the lowest score always at the root for O(log k) eviction. Same explicit
 * sift-up/sift-down technique as {@code MinHeap} in distributed-task-scheduler and the per-node
 * bounded heap in distributed-autocomplete, repurposed here for k-NN top-k selection instead of
 * job due-time or prefix-suggestion ranking.
 */
public class BoundedTopKHeap {

    private final ScoredChunk[] heap;
    private int size = 0;

    public BoundedTopKHeap(int capacity) {
        this.heap = new ScoredChunk[capacity];
    }

    public void offer(ScoredChunk candidate) {
        if (heap.length == 0) {
            return;
        }
        if (size < heap.length) {
            heap[size] = candidate;
            siftUp(size);
            size++;
        } else if (candidate.score() > heap[0].score()) {
            heap[0] = candidate;
            siftDown(0);
        }
    }

    public List<ScoredChunk> drainSortedDescending() {
        List<ScoredChunk> result = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            result.add(heap[i]);
        }
        result.sort((a, b) -> Double.compare(b.score(), a.score()));
        return result;
    }

    private void siftUp(int i) {
        while (i > 0) {
            int parent = (i - 1) / 2;
            if (heap[parent].score() <= heap[i].score()) {
                break;
            }
            swap(i, parent);
            i = parent;
        }
    }

    private void siftDown(int i) {
        while (true) {
            int left = 2 * i + 1;
            int right = 2 * i + 2;
            int smallest = i;
            if (left < size && heap[left].score() < heap[smallest].score()) {
                smallest = left;
            }
            if (right < size && heap[right].score() < heap[smallest].score()) {
                smallest = right;
            }
            if (smallest == i) {
                break;
            }
            swap(i, smallest);
            i = smallest;
        }
    }

    private void swap(int i, int j) {
        ScoredChunk tmp = heap[i];
        heap[i] = heap[j];
        heap[j] = tmp;
    }
}
