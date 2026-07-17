package com.sanamuni.ragqa.gateway;

import com.anthropic.client.AnthropicClient;
import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.CacheControlEphemeral;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.TextBlockParam;
import com.anthropic.models.messages.TextBlock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class AnthropicClaudeGateway implements ClaudeGateway {

    private static final long MAX_TOKENS = 2048L;

    private static final String SYSTEM_INSTRUCTIONS = """
            You are a Q&A assistant over a portfolio of software project READMEs and code comments.
            Answer only using the retrieved context provided below. If the context does not contain
            the answer, say so plainly instead of guessing. Cite which project a fact came from when
            it's clear from the context.""";

    private final AnthropicClient client;
    private final String model;

    public AnthropicClaudeGateway(AnthropicClient client, @Value("${claude.model}") String model) {
        this.client = client;
        this.model = model;
    }

    @Override
    public String generateAnswer(String retrievedContext, String question) {
        try {
            TextBlockParam instructions = TextBlockParam.builder()
                    .text(SYSTEM_INSTRUCTIONS)
                    .build();

            TextBlockParam cachedContext = TextBlockParam.builder()
                    .text(retrievedContext)
                    .cacheControl(CacheControlEphemeral.builder().build())
                    .build();

            MessageCreateParams params = MessageCreateParams.builder()
                    .model(model)
                    .maxTokens(MAX_TOKENS)
                    .systemOfTextBlockParams(List.of(instructions, cachedContext))
                    .addUserMessage(question)
                    .build();

            Message response = client.messages().create(params);
            return extractText(response);
        } catch (AnthropicException e) {
            throw new ClaudeGatewayException("Claude answer generation failed", e);
        }
    }

    private String extractText(Message message) {
        return message.content().stream()
                .flatMap(block -> block.text().stream())
                .findFirst()
                .map(TextBlock::text)
                .orElseThrow(() -> new IllegalStateException("No text content in Claude response"));
    }
}
