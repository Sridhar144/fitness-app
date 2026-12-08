package com.fitness.aiservice.service;

import com.fitness.aiservice.model.Activity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.aiservice.model.Recommendation;
import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class ActivityAiService {
    private final GeminiService geminiService;

    private static final ObjectMapper objectMapper =
            new ObjectMapper().configure(
                    DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                    false
            );

    public Recommendation generateRecommendation(Activity activity){
        if (activity == null || activity.getId() == null
                || activity.getId().isBlank()) {
            throw new IllegalArgumentException(
                    "Activity and activity ID are required");
        }
        String prompt = createPromptForActivity(activity);
        String airesponse = geminiService.getAnswer(prompt);
        log.debug("AI generated response for activity: {}", activity.getId());

        String json = extractJson(airesponse);

        final Recommendation recommendation;

        try {
            recommendation = objectMapper.readValue(
                    json, Recommendation.class);

        } catch (JsonProcessingException e) {

            log.error("Invalid recommendation JSON for activity: {}",
                    activity.getId(), e);

            throw new IllegalStateException(
                    "Could not parse AI recommendation", e);
        }

        // Attach the activity information to the recommendation.
        recommendation.setActivityId(activity.getId());
        recommendation.setUserId(activity.getUserId());
        recommendation.setActivityType(activity.getType());

        if (recommendation.getRecommendation() == null
                || recommendation.getRecommendation().isBlank()) {
            throw new IllegalStateException(
                    "Generated recommendation is missing");
        }

        // Avoid null collections in the API response.
        if (recommendation.getImprovements() == null) {
            recommendation.setImprovements(List.of());
        }

        if (recommendation.getSuggestions() == null) {
            recommendation.setSuggestions(List.of());
        }

        if (recommendation.getSafety() == null) {
            recommendation.setSafety(List.of());
        }

        return recommendation;
    }

    private String extractJson(String generatedText) {

        if (generatedText == null || generatedText.isBlank()) {
            throw new IllegalStateException(
                    "Gemini returned empty recommendation text");
        }

        String cleaned = generatedText.trim();

        // Remove Markdown JSON fences if Gemini includes them.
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
                    "Gemini response does not contain valid JSON");
        }

        return cleaned.substring(firstBrace, lastBrace + 1);
    }


    private String createPromptForActivity(Activity activity) {
        return """ 
                  Analyze this fitness activity and provide detailed recommendations in the following format
                  {
                      "analysis" : {
                          "overall": "Overall analysis here",
                          "pace": "Pace analysis here",
                          "heartRate": "Heart rate analysis here",
                          "CaloriesBurned": "Calories Burned here"
                      },
                      "improvements": [
                          {
                              "area": "Area name",
                              "recommendation": "Detailed Recommendation"
                          }
                      ],
                      "suggestions" : [
                          {
                              "workout": "Workout name",
                              "description": "Detailed workout description"
                          }
                      ],
                      "safety": [
                          "Safety point 1",
                          "Safety point 2"
                      ]
                  }
                
                  Analyze this activity:
                  Activity Type: %s
                  Duration: %d minutes
                  calories Burned: %d
                  Additional Metrics: %s
                
                  Provide practical recommendations focused on
                performance, improvement, next workouts and safety.

                Do not invent measurements that are not provided.
                Do not present the output as a medical diagnosis.
                """.formatted(
                activity.getType(),
                activity.getDuration(),
                activity.getCaloriesBurned(),
                activity.getAdditionalMetrics()
        );


    }

}
