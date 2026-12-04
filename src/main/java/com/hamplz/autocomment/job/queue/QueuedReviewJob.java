package com.hamplz.autocomment.job.queue;

import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;

public record QueuedReviewJob(
    PullRequestWebhook webhook,
    String rawPayload
) {
}
