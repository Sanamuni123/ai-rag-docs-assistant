package com.sanamuni.ragqa.core;

/** Hand-rolled cosine similarity — no linear-algebra library, matching the rest of the portfolio's "build it yourself first" pattern. */
public final class CosineSimilarity {

    public static double of(double[] a, double[] b) {
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private CosineSimilarity() {
    }
}
