package com.sanamuni.ragqa.chunk;

import com.sanamuni.ragqa.core.DocumentChunk;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReadmeChunkerTest {

    @Test
    void splitsIntoOneChunkPerLevelTwoHeading() {
        String markdown = """
                # Some Project

                Intro text here.

                ## Architecture

                Architecture body text.

                ## Design decisions

                Design body text.
                """;

        List<DocumentChunk> chunks = ReadmeChunker.chunk("some-project", "README.md", markdown);

        assertThat(chunks).hasSize(3);
        assertThat(chunks.get(0).heading()).isEqualTo("Introduction");
        assertThat(chunks.get(0).text()).contains("Intro text here.");
        assertThat(chunks.get(1).heading()).isEqualTo("Architecture");
        assertThat(chunks.get(1).text()).contains("Architecture body text.");
        assertThat(chunks.get(2).heading()).isEqualTo("Design decisions");
        assertThat(chunks.get(2).text()).contains("Design body text.");
    }

    @Test
    void emptySectionsAreSkipped() {
        String markdown = """
                ## Empty

                ## NotEmpty
                Has content.
                """;

        List<DocumentChunk> chunks = ReadmeChunker.chunk("repo", "README.md", markdown);

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).heading()).isEqualTo("NotEmpty");
    }

    @Test
    void everyChunkCarriesRepoAndFileMetadata() {
        String markdown = "## Section\nBody\n";
        List<DocumentChunk> chunks = ReadmeChunker.chunk("my-repo", "README.md", markdown);

        assertThat(chunks.get(0).sourceRepo()).isEqualTo("my-repo");
        assertThat(chunks.get(0).sourceFile()).isEqualTo("README.md");
    }
}
