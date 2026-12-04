package com.hamplz.autocomment.job.deduplication;

import com.hamplz.autocomment.config.ReviewDeduplicationProperties;
import com.hamplz.autocomment.redis.ReviewRedisKeyFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReviewRequestDeduplicationServiceTest {

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private ReviewRequestDeduplicationService deduplicationService;

    private static final Duration TTL = Duration.ofHours(1);

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue())
            .thenReturn(valueOperations);

        deduplicationService =
            new ReviewRequestDeduplicationService(
                redisTemplate,
                new ReviewDeduplicationProperties(TTL),
                new ReviewRedisKeyFactory()
            );
    }

    @Test
    void 신규_DeliveryId는_처리를_허용한다() {
        // given
        String deliveryId = "delivery-1";

        when(valueOperations.setIfAbsent(
            "review:dedup:delivery:delivery-1",
            "in-progress",
            TTL
        )).thenReturn(true);

        // when & then
        assertTrue(deduplicationService.tryStart(deliveryId));
    }

    @Test
    void 이미_존재하는_DeliveryId는_처리를_거부한다() {
        // given
        String deliveryId = "delivery-1";

        when(valueOperations.setIfAbsent(
            "review:dedup:delivery:delivery-1",
            "in-progress",
            TTL
        )).thenReturn(false);

        // when & then
        assertFalse(deduplicationService.tryStart(deliveryId));
    }

    @Test
    void 동일한_DeliveryId가_재요청되면_한번만_허용한다() {
        // given
        String deliveryId = "delivery-1";

        when(valueOperations.setIfAbsent(
            "review:dedup:delivery:delivery-1",
            "in-progress",
            TTL
        )).thenReturn(true, false);

        // when & then
        assertTrue(deduplicationService.tryStart(deliveryId));
        assertFalse(deduplicationService.tryStart(deliveryId));
    }

    @Test
    void 서로_다른_DeliveryId는_각각_처리를_허용한다() {
        // given
        when(valueOperations.setIfAbsent(
            "review:dedup:delivery:delivery-1",
            "in-progress",
            TTL
        )).thenReturn(true);

        when(valueOperations.setIfAbsent(
            "review:dedup:delivery:delivery-2",
            "in-progress",
            TTL
        )).thenReturn(true);

        // when & then
        assertTrue(deduplicationService.tryStart("delivery-1"));
        assertTrue(deduplicationService.tryStart("delivery-2"));
    }
}