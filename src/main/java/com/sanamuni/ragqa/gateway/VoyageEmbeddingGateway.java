package com.sanamuni.ragqa.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Raw HTTP client for the Voyage AI embeddings API (no official Java SDK exists). Batches
 * requests at {@link #MAX_BATCH_SIZE} texts to stay under Voyage's per-request batch limit.
 */
@Component
public class VoyageEmbeddingGateway implements EmbeddingGateway {

    private static final URI ENDPOINT = URI.create("https://api.voyageai.com/v1/embeddings");
    private static final int MAX_BATCH_SIZE = 100;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;

    public VoyageEmbeddingGateway(ObjectMapper objectMapper,
                                  @Value("${voyage.api-key}") String apiKey,
                                  @Value("${voyage.model}") String model) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public List<double[]> embed(List<String> texts, String inputType) {
        List<double[]> results = new ArrayList<>(texts.size());
        for (int start = 0; start < texts.size(); start += MAX_BATCH_SIZE) {
            List<String> batch = texts.subList(start, Math.min(start + MAX_BATCH_SIZE, texts.size()));
            results.addAll(embedBatch(batch, inputType));
        }
        return results;
    }

    private List<double[]> embedBatch(List<String> batch, String inputType) {
        try {
            String requestBody = objectMapper.writeValueAsString(Map.of(
                    "input", batch,
                    "model", model,
                    "input_type", inputType));

            HttpRequest request = HttpRequest.newBuilder(ENDPOINT)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(60))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new EmbeddingGatewayException(
                        "Voyage API returned HTTP " + response.statusCode() + ": " + response.body());
            }

            return parseEmbeddings(response.body());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new EmbeddingGatewayException("Voyage embeddings request failed", e);
        }
    }

    private List<double[]> parseEmbeddings(String responseBody) throws IOException {
        JsonNode root = objectMapper.readTree(responseBody);
        JsonNode data = root.get("data");

        double[][] byIndex = new double[data.size()][];
        for (JsonNode item : data) {
            int index = item.get("index").asInt();
            JsonNode embeddingNode = item.get("embedding");
            double[] vector = new double[embeddingNode.size()];
            for (int i = 0; i < vector.length; i++) {
                vector[i] = embeddingNode.get(i).asDouble();
            }
            byIndex[index] = vector;
        }

        List<double[]> vectors = new ArrayList<>(byIndex.length);
        for (double[] vector : byIndex) {
            vectors.add(vector);
        }
        return vectors;
    }
}
