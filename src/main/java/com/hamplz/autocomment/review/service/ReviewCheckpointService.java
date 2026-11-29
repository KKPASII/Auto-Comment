package com.hamplz.autocomment.review.service;

import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ReviewCheckpointService {

    private final StringRedisTemplate redisTemplate;
    private final ReviewRedisKeyFactory reviewRedisKeyFactory;

    public ReviewCheckpointService(
        StringRedisTemplate redisTemplate,
        ReviewRedisKeyFactory reviewRedisKeyFactory
    ) {
        this.redisTemplate = redisTemplate;
        this.reviewRedisKeyFactory = reviewRedisKeyFactory;
    }

    public Optional<String> getLastReviewedSha(PullRequestWebhook webhook) {
        String key = reviewRedisKeyFactory.checkpointKey(webhook);

        String sha = redisTemplate.opsForValue().get(key);

        return Optional.ofNullable(sha);
    }


    public void saveLastReviewedSha(PullRequestWebhook webhook) {
        String key = reviewRedisKeyFactory.checkpointKey(webhook);

        redisTemplate.opsForValue().set(key, webhook.headSha());
    }
}
