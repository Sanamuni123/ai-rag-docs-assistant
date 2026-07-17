package com.sanamuni.ragqa.core;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CosineSimilarityTest {

    @Test
    void identicalVectorsScoreOne() {
        double[] a = {1, 2, 3};
        assertThat(CosineSimilarity.of(a, a)).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void orthogonalVectorsScoreZero() {
        double[] a = {1, 0};
        double[] b = {0, 1};
        assertThat(CosineSimilarity.of(a, b)).isCloseTo(0.0, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void oppositeVectorsScoreNegativeOne() {
        double[] a = {1, 2, 3};
        double[] b = {-1, -2, -3};
        assertThat(CosineSimilarity.of(a, b)).isCloseTo(-1.0, org.assertj.core.data.Offset.offset(1e-9));
    }

    @Test
    void zeroVectorScoresZeroWithoutNaN() {
        double[] zero = {0, 0, 0};
        double[] other = {1, 2, 3};
        assertThat(CosineSimilarity.of(zero, other)).isEqualTo(0.0);
    }
}
