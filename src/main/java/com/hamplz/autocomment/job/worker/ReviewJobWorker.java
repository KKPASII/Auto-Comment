package com.hamplz.autocomment.job.worker;

import com.hamplz.autocomment.config.ReviewQueueProperties;
import com.hamplz.autocomment.job.queue.QueuedReviewJob;
import com.hamplz.autocomment.job.queue.ReviewJobQueueService;
import com.hamplz.autocomment.job.status.ReviewJobStatus;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
    name = ReviewQueueProperties.WORKER_ENABLED_PROPERTY,
    havingValue = ReviewQueueProperties.WORKER_ENABLED_VALUE,
    matchIfMissing = true
)
public class ReviewJobWorker {

    private final ReviewJobQueueService reviewJobQueueService;
    private final AsyncReviewService asyncReviewService;
    private final MeterRegistry meterRegistry;

    private volatile boolean ready = false;

    public ReviewJobWorker(
        ReviewJobQueueService reviewJobQueueService,
        AsyncReviewService asyncReviewService, MeterRegistry meterRegistry
    ) {
        this.reviewJobQueueService = reviewJobQueueService;
        this.asyncReviewService = asyncReviewService;
        this.meterRegistry = meterRegistry;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void restoreProcessingJobs() {
        reviewJobQueueService.restoreProcessingJobs();
        ready = true;
    }

    @Scheduled(initialDelay = 60_000, fixedRate = 60_000)
    public void requeueDeadLetterJobs() {
        if (!ready) {
            return;
        }

        reviewJobQueueService.requeueDeadLetterJob();
    }

    @Scheduled(fixedDelayString = ReviewQueueProperties.POLL_DELAY_PLACEHOLDER)
    public void poll() {

        if (!ready) {
            return;
        }

        try {
            reviewJobQueueService.claimNext().ifPresent(this::process);
        } catch (RuntimeException e) {
            ready = false;
            throw e;
        }
    }

    private void process(QueuedReviewJob job) {
        Timer.Sample sample = Timer.start(meterRegistry);

        try {
            ReviewJobStatus status = asyncReviewService.review(job.job());

            if (status == ReviewJobStatus.SUCCESS) {
                reviewJobQueueService.complete(job);
            }
            else {
                reviewJobQueueService.moveToDeadLetterQueue();
            }

            meterRegistry.counter("review.worker.jobs.completed").increment();

        } finally {
            sample.stop(meterRegistry.timer("review.worker.job.duration"));
        }
    }
}
