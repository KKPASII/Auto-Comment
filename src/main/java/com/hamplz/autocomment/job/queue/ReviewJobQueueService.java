package com.hamplz.autocomment.job.queue;

import com.hamplz.autocomment.config.ReviewQueueProperties;
import org.springframework.data.redis.connection.RedisListCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ReviewJobQueueService {

    private static final long REMOVE_ONE_MATCHING_JOB = 1L;

    private final StringRedisTemplate redisTemplate;
    private final ReviewQueueProperties reviewQueueProperties;
    private final ReviewJobPayloadMapper reviewJobPayloadMapper;

    public ReviewJobQueueService(
        StringRedisTemplate redisTemplate,
        ReviewQueueProperties reviewQueueProperties,
        ReviewJobPayloadMapper reviewJobPayloadMapper
    ) {
        this.redisTemplate = redisTemplate;
        this.reviewQueueProperties = reviewQueueProperties;
        this.reviewJobPayloadMapper = reviewJobPayloadMapper;
    }

    public void enqueue(ReviewJob job) {
        String key = queueKey();
        String payload = reviewJobPayloadMapper.serialize(job);

        redisTemplate.opsForList().leftPush(key, payload);
    }

    public Optional<QueuedReviewJob> claimNext() {

        String payload = redisTemplate.opsForList().move(
            queueKey(),
            RedisListCommands.Direction.RIGHT,
            processingQueueKey(),
            RedisListCommands.Direction.LEFT
        );

        if (payload == null) {
            return Optional.empty();
        }

        ReviewJob job = reviewJobPayloadMapper.deserialize(payload);

        QueuedReviewJob queuedJob = new QueuedReviewJob(job, payload);

        return Optional.of(queuedJob);
    }

    public void complete(QueuedReviewJob job) {
        redisTemplate.opsForList()
            .remove(
                processingQueueKey(),
                REMOVE_ONE_MATCHING_JOB,
                job.rawPayload());
    }

    public void restoreProcessingJobs() {

        while (true) {
            String payload = redisTemplate.opsForList().move(
                processingQueueKey(),
                RedisListCommands.Direction.LEFT,
                queueKey(),
                RedisListCommands.Direction.RIGHT
            );

            if (payload == null) {
                break;
            }
        }
    }

    public void moveToDeadLetterQueue() {
        String payload = redisTemplate.opsForList().move(
            processingQueueKey(),
            RedisListCommands.Direction.LEFT,
            deadLetterKey(),
            RedisListCommands.Direction.LEFT
        );

        if (payload == null) {
            throw new IllegalStateException("No processing job to move");
        }
    }

    public boolean requeueDeadLetterJob() {
        String payload = redisTemplate.opsForList().move(
            deadLetterKey(),
            RedisListCommands.Direction.RIGHT,
            queueKey(),
            RedisListCommands.Direction.RIGHT
        );

        return payload != null;
    }

    private String queueKey() {
        return reviewQueueProperties.key();
    }

    private String processingQueueKey() {
        return reviewQueueProperties.processingKey();
    }

    private String deadLetterKey() {
        return reviewQueueProperties.deadLetterKey();
    }

    public long waitingQueueSize() {
        Long size = redisTemplate.opsForList().size(queueKey());
        return size == null ? 0 : size;
    }

    public long processingQueueSize() {
        Long size = redisTemplate.opsForList().size(processingQueueKey());
        return size == null ? 0 : size;
    }

    public long deadLetterQueueSize() {
        Long size = redisTemplate.opsForList().size(deadLetterKey());
        return size == null ? 0 : size;
    }
}
