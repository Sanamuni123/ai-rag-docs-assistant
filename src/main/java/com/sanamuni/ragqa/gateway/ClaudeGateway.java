package com.sanamuni.ragqa.gateway;

/** Port over Claude generation. The only implementation is {@link AnthropicClaudeGateway}, keeping every {@code com.anthropic.*} import out of the service layer. */
public interface ClaudeGateway {

    /** {@code retrievedContext} is sent as a cached system block so repeat/follow-up queries over the same context avoid re-billing it in full. */
    String generateAnswer(String retrievedContext, String question);
}
