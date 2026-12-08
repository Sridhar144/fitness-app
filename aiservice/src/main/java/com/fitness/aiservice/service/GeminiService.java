
package com.fitness.aiservice.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.Map;

@Service
@Slf4j
public class GeminiService {

    private final WebClient webClient;

    // Dedicated Jackson 2 mapper for the Gemini response.
    private static final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${gemini.api.url}")
    private String geminiApiUrl;

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    public GeminiService(WebClient webClient) {
        this.webClient = webClient;
    }

    public String getAnswer(String question) {

        Map<String, Object> requestBody = Map.of(
                "contents", new Object[]{
                        Map.of("parts", new Object[]{
                                Map.of("text", question)
                        })
                }
        );

        try {
            String apiResponse = webClient.post()
                    .uri(geminiApiUrl + geminiApiKey)
                    .header("Content-Type", "application/json")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (apiResponse == null || apiResponse.isBlank()) {
                throw new IllegalStateException(
                        "Gemini returned an empty response");
            }

            return extractGeneratedText(apiResponse);

        } catch (WebClientResponseException e) {

            log.error("Gemini API failed. Status: {}, Response: {}",
                    e.getStatusCode(),
                    e.getResponseBodyAsString());

            // Let the listener handle the failure.
            throw e;
        }
    }

    private String extractGeneratedText(String apiResponse) {

        try {
            JsonNode root = objectMapper.readTree(apiResponse);

            JsonNode parts = root.path("candidates")
                    .path(0)
                    .path("content")
                    .path("parts");

            StringBuilder generatedText = new StringBuilder();

            if (parts.isArray()) {
                for (JsonNode part : parts) {

                    JsonNode textNode = part.get("text");

                    if (textNode != null && textNode.isTextual()) {
                        generatedText.append(textNode.asText());
                    }
                }
            }

            if (generatedText.length() == 0) {
                throw new IllegalStateException(
                        "Gemini response did not contain generated text: "
                                + apiResponse);
            }

            return generatedText.toString().trim();

        } catch (JsonProcessingException e) {
            throw new IllegalStateException(
                    "Failed to parse Gemini API response", e);
        }
    }
}
