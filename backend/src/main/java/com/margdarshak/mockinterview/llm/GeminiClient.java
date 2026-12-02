package com.margdarshak.mockinterview.llm;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class GeminiClient implements LlmClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final ObjectMapper mapper;
    private final HttpClient http;
    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final int timeoutSeconds;
    private final int maxAttempts;

    public GeminiClient(ObjectMapper mapper,
            @Value("${gemini.api-key:}") String apiKey,
            @Value("${gemini.model}") String model,
            @Value("${gemini.base-url}") String baseUrl,
            @Value("${gemini.timeout-seconds:25}") int timeoutSeconds,
            @Value("${gemini.max-attempts:2}") int maxAttempts) {
        this.mapper = mapper;
        this.apiKey = apiKey;
        this.model = model;
        this.baseUrl = baseUrl;
        this.timeoutSeconds = timeoutSeconds;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    @Override
    public String generateJson(String prompt) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new LlmException(
                    "The evaluation service is not configured (GEMINI_API_KEY is missing on the server).", false);
        }

        String body;
        try {
            body = mapper.writeValueAsString(Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                    "generationConfig", Map.of("temperature", 0.2, "responseMimeType", "application/json")));
        } catch (JsonProcessingException e) {
            throw new LlmException("Could not build the evaluation request.", false);
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/models/" + model + ":generateContent"))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        LlmException last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
                int code = response.statusCode();
                if (code == 200) {
                    return extractText(response.body());
                }
                boolean retryable = code == 429 || code >= 500;
                log.warn("Gemini returned HTTP {} (attempt {}/{})", code, attempt, maxAttempts);
                last = new LlmException("The AI service returned an error (HTTP " + code + ").", retryable);
                if (!retryable) {
                    throw last;
                }
            } catch (IOException e) {
                log.warn("Gemini call failed: {} (attempt {}/{})", e.getClass().getSimpleName(), attempt, maxAttempts);
                last = new LlmException("The AI service could not be reached or timed out.", true);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new LlmException("The evaluation was interrupted.", false);
            }
            if (attempt < maxAttempts) {
                pause(800L * attempt);
            }
        }
        throw last;
    }

    private String extractText(String responseBody) {
        try {
            JsonNode text = mapper.readTree(responseBody)
                    .path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (!text.isTextual() || text.asText().isBlank()) {
                throw new LlmException("The AI service returned an empty response.", false);
            }
            return text.asText();
        } catch (JsonProcessingException e) {
            throw new LlmException("The AI service returned an unreadable response.", false);
        }
    }

    private void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("The evaluation was interrupted.", false);
        }
    }
}
