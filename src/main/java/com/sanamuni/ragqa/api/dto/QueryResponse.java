package com.sanamuni.ragqa.api.dto;

import java.util.List;

public record QueryResponse(String answer, List<SourceCitation> sources) {
}
