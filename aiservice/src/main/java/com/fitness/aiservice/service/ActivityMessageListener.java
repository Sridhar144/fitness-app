
package com.fitness.aiservice.service;

import com.fitness.aiservice.model.Activity;
import com.fitness.aiservice.model.Recommendation;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

@Service
@Slf4j
@RequiredArgsConstructor
public class ActivityMessageListener {

    private final ActivityAiService activityAiService;
    private final RecommendationService recommendationService;

    @RabbitListener(queues = "${rabbitmq.queue.name}")
    public void processActivity(Activity activity) {

        if (activity == null || activity.getId() == null
                || activity.getId().isBlank()) {

            throw new IllegalArgumentException(
                    "Received activity has no ID");
        }

        String activityId = activity.getId();

        log.info("Received activity for processing: {}", activityId);

        // STEP 1: Check if recommendation already exists.
        if (recommendationService.existsForActivity(activityId)) {

            log.info(
                    "Recommendation already exists for activity {}. Skipping.",
                    activityId);

            return;
        }

        // STEP 2: Generate structured recommendation using Gemini.
        Recommendation recommendation =
                activityAiService.generateRecommendation(activity);

        // STEP 3: Save recommendation into MongoDB.
        try {

            Recommendation saved =
                    recommendationService.saveRecommendation(recommendation);

            log.info(
                    "Recommendation successfully saved. ID: {}, Activity ID: {}",
                    saved.getId(),
                    activityId
            );

        } catch (DuplicateKeyException e) {

            // Another consumer may have saved it concurrently.
            log.info(
                    "Recommendation already saved for activity {}",
                    activityId
            );
        }
    }
}
