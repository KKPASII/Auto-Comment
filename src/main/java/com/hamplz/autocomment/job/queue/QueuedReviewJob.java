package com.hamplz.autocomment.job.queue;

public record QueuedReviewJob(
    ReviewJob job,
    String rawPayload
) {
}
