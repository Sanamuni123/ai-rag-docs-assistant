package com.sanamuni.ragqa.chunk;

import com.sanamuni.ragqa.core.DocumentChunk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class JavadocChunkerTest {

    @Test
    void extractsJavadocPairedWithFollowingSignature() {
        String source = """
                package com.example;

                public class Foo {
                    /**
                     * Computes the frobnicated value.
                     * @param x the input
                     */
                    public int frobnicate(int x) {
                        return x;
                    }
                }
                """;

        List<DocumentChunk> chunks = JavadocChunker.chunk("repo", "Foo.java", source);

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).heading()).contains("frobnicate");
        assertThat(chunks.get(0).text()).contains("Computes the frobnicated value.");
        assertThat(chunks.get(0).text()).doesNotContain("/**").doesNotContain("*/");
    }

    @Test
    void fileWithNoJavadocProducesNoChunks() {
        String source = "public class Bar { public void baz() {} }";
        assertThat(JavadocChunker.chunk("repo", "Bar.java", source)).isEmpty();
    }

    @Test
    void multipleJavadocBlocksProduceMultipleChunks() {
        String source = """
                /**
                 * First method.
                 */
                public void first() {}

                /**
                 * Second method.
                 */
                public void second() {}
                """;

        List<DocumentChunk> chunks = JavadocChunker.chunk("repo", "Multi.java", source);

        assertThat(chunks).hasSize(2);
        assertThat(chunks.get(0).text()).contains("First method.");
        assertThat(chunks.get(1).text()).contains("Second method.");
    }
}
