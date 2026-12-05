package com.hamplz.autocomment.job.progress;

import com.hamplz.autocomment.redis.ReviewRedisKeyFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

@Service
public class ReviewJobProgressService {

    private static final String REVIEW_CONTENT_FILED = "reviewContent";
    private static final String AI_REVIEW_STATUS_FILED = "aiReviewStatus";
    private static final String COMMENT_STATUS_FIELD = "commentStatus";
    private static final String SAVE_REVIEW_STATUS_FIELD = "saveReviewStatus";
    private static final String SUCCESS = "SUCCESS";

    private final StringRedisTemplate stringRedisTemplate;
    private final ReviewRedisKeyFactory reviewRedisKeyFactory;

    public ReviewJobProgressService(StringRedisTemplate stringRedisTemplate, ReviewRedisKeyFactory reviewRedisKeyFactory) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.reviewRedisKeyFactory = reviewRedisKeyFactory;
    }

    public Optional<String> getReviewContent(String jobId) {
        String key = reviewRedisKeyFactory.jobProgressKey(jobId);

        String content = (String) stringRedisTemplate.opsForHash()
            .get(key, REVIEW_CONTENT_FILED);

        return Optional.ofNullable(content);
    }

    public void saveReviewContent(
        String jobId,
        String fromSha,
        String toSha,
        String reviewContent
    ) {
        String key = reviewRedisKeyFactory.jobProgressKey(jobId);

        Map<String, String> values = Map.of(
            REVIEW_CONTENT_FILED, reviewContent,
            AI_REVIEW_STATUS_FILED, SUCCESS,
            "fromSha", fromSha,
            "toSha", toSha
        );

        stringRedisTemplate.opsForHash().putAll(key, values);
    }

    public boolean isCommentSuccess(String jobId) {
        return isSucceeded(jobId, COMMENT_STATUS_FIELD);
    }

    public boolean isSaveReviewStatus(String jobId) {
        return isSucceeded(jobId, SAVE_REVIEW_STATUS_FIELD);
    }

    public void markCommentSucceeded(String jobId) {
        markSucceeded(jobId, COMMENT_STATUS_FIELD);
    }

    public void markSaveReviewSucceeded(String jobId) {
        markSucceeded(jobId, SAVE_REVIEW_STATUS_FIELD);
    }

    private boolean isSucceeded(String jobId, String field) {
        String key = reviewRedisKeyFactory.jobProgressKey(jobId);

        return SUCCESS.equals(stringRedisTemplate.opsForHash().get(key, field));
    }

    private void markSucceeded(String jobId, String field) {
        String key = reviewRedisKeyFactory.jobProgressKey(jobId);

        stringRedisTemplate.opsForHash().put(key, field, SUCCESS);
    }
}
