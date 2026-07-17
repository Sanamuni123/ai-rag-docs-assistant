package com.sanamuni.ragqa.gateway;

import java.util.List;

/** Port over the embedding provider. Voyage AI has no official Java SDK, so the implementation is raw HTTP. */
public interface EmbeddingGateway {

    /** @param inputType Voyage's asymmetric-embedding hint: {@code "document"} when indexing, {@code "query"} when searching. */
    List<double[]> embed(List<String> texts, String inputType);
}
