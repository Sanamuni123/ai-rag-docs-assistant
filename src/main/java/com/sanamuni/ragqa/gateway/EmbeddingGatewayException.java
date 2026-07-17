package com.sanamuni.ragqa.gateway;

public class EmbeddingGatewayException extends RuntimeException {
    public EmbeddingGatewayException(String message, Throwable cause) {
        super(message, cause);
    }

    public EmbeddingGatewayException(String message) {
        super(message);
    }
}
