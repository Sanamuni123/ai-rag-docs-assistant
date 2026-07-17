package com.sanamuni.ragqa.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sanamuni.ragqa.api.dto.IngestRequest;
import com.sanamuni.ragqa.api.dto.IngestResponse;
import com.sanamuni.ragqa.api.dto.QueryRequest;
import com.sanamuni.ragqa.api.dto.QueryResponse;
import com.sanamuni.ragqa.api.dto.SourceCitation;
import com.sanamuni.ragqa.service.IngestionService;
import com.sanamuni.ragqa.service.RagQaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RagController.class)
@TestPropertySource(properties = "rag.default-top-k=5")
class RagControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private IngestionService ingestionService;

    @MockBean
    private RagQaService ragQaService;

    @Test
    void ingestReturnsChunkCount() throws Exception {
        when(ingestionService.ingest(anyList())).thenReturn(new IngestResponse(2, 42));

        mockMvc.perform(post("/api/v1/ingest")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new IngestRequest(List.of("/repo1", "/repo2")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reposScanned").value(2))
                .andExpect(jsonPath("$.chunksIndexed").value(42));
    }

    @Test
    void ingestRejectsEmptyRepoList() throws Exception {
        mockMvc.perform(post("/api/v1/ingest")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new IngestRequest(List.of()))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void queryReturnsAnswerAndSources() throws Exception {
        when(ragQaService.answer(anyString(), anyInt())).thenReturn(
                new QueryResponse("Because range queries are easy to shard by prefix.",
                        List.of(new SourceCitation("distributed-autocomplete", "README.md", "Sharding strategy", 0.92))));

        mockMvc.perform(post("/api/v1/query")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new QueryRequest("Why prefix sharding?", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("Because range queries are easy to shard by prefix."))
                .andExpect(jsonPath("$.sources[0].repo").value("distributed-autocomplete"));
    }

    @Test
    void queryOnEmptyIndexReturnsConflict() throws Exception {
        when(ragQaService.answer(anyString(), anyInt()))
                .thenThrow(new IllegalStateException("The vector index is empty — call POST /api/v1/ingest first"));

        mockMvc.perform(post("/api/v1/query")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(new QueryRequest("anything", null))))
                .andExpect(status().isConflict());
    }
}
