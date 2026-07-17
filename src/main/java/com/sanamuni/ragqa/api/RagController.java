package com.sanamuni.ragqa.api;

import com.sanamuni.ragqa.api.dto.IngestRequest;
import com.sanamuni.ragqa.api.dto.IngestResponse;
import com.sanamuni.ragqa.api.dto.QueryRequest;
import com.sanamuni.ragqa.api.dto.QueryResponse;
import com.sanamuni.ragqa.service.IngestionService;
import com.sanamuni.ragqa.service.RagQaService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RagController {

    private final IngestionService ingestionService;
    private final RagQaService ragQaService;
    private final int defaultTopK;

    public RagController(IngestionService ingestionService, RagQaService ragQaService,
                          @Value("${rag.default-top-k}") int defaultTopK) {
        this.ingestionService = ingestionService;
        this.ragQaService = ragQaService;
        this.defaultTopK = defaultTopK;
    }

    @PostMapping("/ingest")
    public ResponseEntity<IngestResponse> ingest(@Valid @RequestBody IngestRequest request) {
        return ResponseEntity.ok(ingestionService.ingest(request.repoPaths()));
    }

    @PostMapping("/query")
    public ResponseEntity<QueryResponse> query(@Valid @RequestBody QueryRequest request) {
        int topK = request.topK() != null ? request.topK() : defaultTopK;
        return ResponseEntity.ok(ragQaService.answer(request.question(), topK));
    }
}
