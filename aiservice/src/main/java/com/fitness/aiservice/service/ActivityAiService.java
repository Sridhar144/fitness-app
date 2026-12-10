
package com.fitness.aiservice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.aiservice.model.Activity;
import com.fitness.aiservice.model.Recommendation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class ActivityAiService {

    private final GeminiService geminiService;

    private static final ObjectMapper objectMapper =
            new ObjectMapper();

    public Recommendation generateRecommendation(Activity activity) {

        String prompt = createPromptForActivity(activity);

        String aiResponse = geminiService.getAnswer(prompt);

        log.info("Received Gemini response for activity: {}",
                activity.getId());

        try {

            String json = extractJson(aiResponse);

            JsonNode root = objectMapper.readTree(json);

            Recommendation recommendation = new Recommendation();

            // Extract overall recommendation.
            recommendation.setRecommendation(
                    extractRecommendationText(root));

            // Handle both String arrays and Object arrays.
            recommendation.setImprovements(
                    extractList(root.path("improvements")));

            recommendation.setSuggestions(
                    extractList(root.path("suggestions")));

            recommendation.setSafety(
                    extractList(root.path("safety")));

            // Attach original activity information.
            recommendation.setActivityId(activity.getId());
            recommendation.setUserId(activity.getUserId());
            recommendation.setActivityType(activity.getType());

            if (recommendation.getRecommendation() == null
                    || recommendation.getRecommendation().isBlank()) {

                throw new IllegalStateException(
                        "Recommendation summary is missing");
            }

            log.info("Recommendation successfully parsed for activity: {}",
                    activity.getId());

            return recommendation;

        } catch (Exception e) {

            log.error("Failed to parse Gemini recommendation for activity: {}",
                    activity.getId(), e);

            throw new IllegalStateException(
                    "Could not parse AI recommendation", e);
        }
    }

    private String extractJson(String response) {

        if (response == null || response.isBlank()) {
            throw new IllegalStateException(
                    "Gemini returned an empty response");
        }

        String cleaned = response.trim();

        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replaceFirst(
                    "^```(?:json)?\\s*", "");

            cleaned = cleaned.replaceFirst(
                    "\\s*```$", "");
        }

        int firstBrace = cleaned.indexOf('{');
        int lastBrace = cleaned.lastIndexOf('}');

        if (firstBrace < 0 || lastBrace < firstBrace) {
            throw new IllegalStateException(
                    "No valid JSON object found in Gemini response");
        }

        return cleaned.substring(firstBrace, lastBrace + 1);
    }

    private String extractRecommendationText(JsonNode root) {

        JsonNode recommendation = root.path("recommendation");

        if (recommendation.isTextual()) {
            return recommendation.asText();
        }

        // Support the original Gemini prompt's "analysis" structure.
        JsonNode analysis = root.path("analysis");

        if (analysis.isObject()) {
            return formatObject(analysis);
        }

        if (recommendation.isObject()) {
            return formatObject(recommendation);
        }

        return null;
    }

    private List<String> extractList(JsonNode node) {

        List<String> result = new ArrayList<>();

        if (node.isArray()) {

            for (JsonNode item : node) {
                String value = convertItemToString(item);

                if (value != null && !value.isBlank()) {
                    result.add(value);
                }
            }

        } else if (node.isObject() || node.isTextual()) {

            // Also support a single object or string.
            String value = convertItemToString(node);

            if (value != null && !value.isBlank()) {
                result.add(value);
            }
        }

        return result;
    }

    private String convertItemToString(JsonNode item) {

        if (item.isTextual()) {
            return item.asText();
        }

        if (item.isObject()) {
            return formatObject(item);
        }

        return null;
    }

    private String formatObject(JsonNode object) {

        List<String> parts = new ArrayList<>();

        Iterator<Map.Entry<String, JsonNode>> fields =
                object.fields();

        while (fields.hasNext()) {

            Map.Entry<String, JsonNode> field = fields.next();

            JsonNode value = field.getValue();

            if (value == null || value.isNull()
                    || value.isContainerNode()) {
                continue;
            }

            String label = field.getKey()
                    .replaceAll("([a-z])([A-Z])", "$1 $2");

            label = Character.toUpperCase(label.charAt(0))
                    + label.substring(1);

            parts.add(label + ": " + value.asText());
        }

        return String.join(" | ", parts);
    }

    private String createPromptForActivity(Activity activity) {

        return """
                Analyze this fitness activity.

                Return ONLY a valid JSON object with this structure:

                {
                  "recommendation": "Overall performance analysis",
                  "improvements": [
                    "Specific improvement and recommendation"
                  ],
                  "suggestions": [
                    "Suggested next workout"
                  ],
                  "safety": [
                    "Relevant safety guideline"
                  ]
                }

                IMPORTANT:
                - Use strings inside improvements, suggestions and safety.
                - Do not use nested objects inside these arrays.
                - Return valid JSON only.
                - Do not include Markdown code fences.
                - Do not invent unavailable activity measurements.
                - Do not provide medical diagnoses.

                Activity Details:

                Activity Type: %s
                Duration: %d minutes
                Calories Burned: %d
                Additional Metrics: %s
                """.formatted(
                activity.getType(),
                activity.getDuration(),
                activity.getCaloriesBurned(),
                activity.getAdditionalMetrics()
        );
    }
}
