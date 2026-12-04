package com.hamplz.autocomment.review;

import com.hamplz.autocomment.redis.ReviewRedisKeyFactory;
import com.hamplz.autocomment.webhook.dto.PullRequestAction;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReviewCheckpointServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private ReviewCheckpointService checkpointService;

    private static final String CHECKPOINT_KEY =
        "review:last-reviewed-sha:test/test:1";

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue())
            .thenReturn(valueOperations);

        checkpointService = new ReviewCheckpointService(
            redisTemplate,
            new ReviewRedisKeyFactory()
        );
    }

    @Test
    void 이전_리뷰가_없으면_빈_Optional을_반환한다() {
        // given
        PullRequestWebhook webhook = createWebhook("abc123");

        when(valueOperations.get(CHECKPOINT_KEY))
            .thenReturn(null);

        // when
        Optional<String> result =
            checkpointService.getLastReviewedSha(webhook);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    void 이전_리뷰_SHA를_조회한다() {
        // given
        PullRequestWebhook webhook = createWebhook("abc123");

        when(valueOperations.get(CHECKPOINT_KEY))
            .thenReturn("prev123");

        // when
        Optional<String> result =
            checkpointService.getLastReviewedSha(webhook);

        // then
        assertEquals(Optional.of("prev123"), result);
    }

    @Test
    void 리뷰가_완료되면_현재_HeadSha를_저장한다() {
        // given
        PullRequestWebhook webhook = createWebhook("abc123");

        // when
        checkpointService.saveLastReviewedSha(webhook);

        // then
        verify(valueOperations)
            .set(CHECKPOINT_KEY, "abc123");
    }

    @Test
    void 동일한_PR의_새로운_커밋은_동일한_Key를_갱신한다() {
        // given
        PullRequestWebhook firstWebhook = createWebhook("abc123");
        PullRequestWebhook secondWebhook = createWebhook("def456");

        // when
        checkpointService.saveLastReviewedSha(firstWebhook);
        checkpointService.saveLastReviewedSha(secondWebhook);

        // then
        var inOrder = inOrder(valueOperations);

        inOrder.verify(valueOperations)
            .set(CHECKPOINT_KEY, "abc123");

        inOrder.verify(valueOperations)
            .set(CHECKPOINT_KEY, "def456");
    }

    private PullRequestWebhook createWebhook(String headSha) {
        return new PullRequestWebhook(
            PullRequestAction.LABELED,
            1,
            "test PR",
            "https://github.com/test/test/pull/1.diff",
            "feature/test",
            headSha,
            "base123",
            "test/test",
            "ai-review:on"
        );
    }
}