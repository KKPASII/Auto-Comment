package com.hamplz.autocomment.job.status;

import com.hamplz.autocomment.config.ReviewStatusProperties;
import com.hamplz.autocomment.job.queue.ReviewJob;
import com.hamplz.autocomment.redis.ReviewRedisKeyFactory;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Service
public class ReviewJobStatusService {

    private static final String STATUS_FIELD = "status";
    private static final String UPDATED_AT_FIELD = "updatedAt";
    private static final String ERROR_MESSAGE_FIELD = "errorMessage";

    private final StringRedisTemplate redisTemplate;
    private final ReviewStatusProperties reviewStatusProperties;
    private final ReviewRedisKeyFactory reviewRedisKeyFactory;

    public ReviewJobStatusService(
        StringRedisTemplate redisTemplate,
        ReviewStatusProperties reviewStatusProperties,
        ReviewRedisKeyFactory reviewRedisKeyFactory
    ) {
        this.redisTemplate = redisTemplate;
        this.reviewStatusProperties = reviewStatusProperties;
        this.reviewRedisKeyFactory = reviewRedisKeyFactory;
    }

    public void markRunning(PullRequestWebhook webhook) {
        save(webhook, ReviewJobStatus.RUNNING, null);
    }

    public void markJobRunning(ReviewJob job) {
        save(job, ReviewJobStatus.RUNNING, null);
    }

    public void markSuccess(PullRequestWebhook webhook) {
        save(webhook, ReviewJobStatus.SUCCESS, null);
    }

    public void markJobSuccess(ReviewJob job) {
        save(job, ReviewJobStatus.SUCCESS, null);
    }

    public void markPartialFailed(PullRequestWebhook webhook, String errorMessage) {
        save(webhook, ReviewJobStatus.PARTIAL_FAILED, errorMessage);
    }

    public void markJobPartialFailed(ReviewJob job, String errorMessage) {
        save(job, ReviewJobStatus.PARTIAL_FAILED, errorMessage);
    }

    public void markFailed(PullRequestWebhook webhook, Exception e) {
        save(webhook, ReviewJobStatus.FAILED, e.getMessage());
    }

    public void markJobFailed(ReviewJob job, Exception e) {
        save(job, ReviewJobStatus.FAILED, e.getMessage());
    }

    private void save(PullRequestWebhook webhook, ReviewJobStatus status, String errorMessage) {
        String key = reviewRedisKeyFactory.statusKey(webhook);
        Map<String, String> values = new HashMap<>();
        values.put(STATUS_FIELD, status.name());
        values.put(UPDATED_AT_FIELD, Instant.now().toString());

        if (errorMessage != null && !errorMessage.isBlank()) {
            values.put(ERROR_MESSAGE_FIELD, errorMessage);
        }

        redisTemplate.opsForHash().putAll(key, values);
        redisTemplate.expire(key, reviewStatusProperties.ttl());
    }

    private void save(ReviewJob job, ReviewJobStatus status, String errorMessage) {
        String key = reviewRedisKeyFactory.jobStatusKey(job.jobId());

        PullRequestWebhook webhook = job.webhook();

        Map<String, String> values = new HashMap<>();

        values.put("jobId", job.jobId());
        values.put("deliveryId", job.deliveryId());
        values.put("status", status.name());

        values.put("attempt", String.valueOf(job.attempt()));
        values.put("createdAt", job.createdAt().toString());
        values.put("updatedAt", Instant.now().toString());

        values.put("repository", webhook.repoFullName());
        values.put("prNumber", String.valueOf(webhook.prNumber()));
        values.put("headSha", webhook.headSha());

        values.put("errorMessage", errorMessage == null ? "" : errorMessage);

        redisTemplate.opsForHash().putAll(key, values);

        redisTemplate.expire(key, reviewStatusProperties.ttl());
    }
}
