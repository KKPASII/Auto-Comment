package com.hamplz.autocomment.job.queue;

import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;

import java.time.Instant;
import java.util.UUID;

public record ReviewJob(
    String jobId,
    String deliveryId,
    PullRequestWebhook webhook,
    int attempt,
    Instant createdAt
) {
    public static ReviewJob create(
        String deliveryId,
        PullRequestWebhook webhook
    ) {
        return new ReviewJob(
            UUID.randomUUID().toString(),
            deliveryId,
            webhook,
            0,
            Instant.now()
        );
    }
}
