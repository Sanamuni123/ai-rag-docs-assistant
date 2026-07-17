package com.sanamuni.ragqa.api.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record IngestRequest(@NotEmpty List<String> repoPaths) {
}
