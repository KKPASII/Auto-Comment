package com.hamplz.autocomment.job.worker;

import com.hamplz.autocomment.job.queue.ReviewJob;
import com.hamplz.autocomment.job.status.ReviewJobStatus;
import com.hamplz.autocomment.review.dispatch.DispatchResult;
import com.hamplz.autocomment.job.status.ReviewJobStatusService;
import com.hamplz.autocomment.review.processor.ReviewProcessor;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import com.hamplz.autocomment.support.metric.ReviewMetrics;

@Service
public class AsyncReviewService {

    private static final Logger log = LoggerFactory.getLogger(AsyncReviewService.class);
    private static final String LOG_REVIEW_STARTED = "Review job started - {} PR #{}";
    private static final String LOG_REVIEW_SUCCEEDED = "Review job succeeded - {} PR #{}";
    private static final String LOG_REVIEW_FAILED = "Review job failed - {} PR #{}";

    //private final PullRequestReviewService pullRequestReviewService;
    private final ReviewProcessor reviewProcessor;
    private final ReviewJobStatusService reviewJobStatusService;
    private final ReviewMetrics reviewMetrics;

    public AsyncReviewService(
        ReviewProcessor reviewProcessor,
        ReviewJobStatusService reviewJobStatusService,
        ReviewMetrics reviewMetrics
    ) {
        this.reviewProcessor = reviewProcessor;
        this.reviewJobStatusService = reviewJobStatusService;
        this.reviewMetrics = reviewMetrics;
    }

//    @Async("reviewTaskExecutor")
//    public void reviewAsync(PullRequestWebhook parsedWebhook) {
//        review(parsedWebhook);
//    }

    @Async("reviewTaskExecutor")
    public void reviewAsync(ReviewJob job) {
        review(job);
    }

//    public ReviewJobStatus review(PullRequestWebhook parsedWebhook) {
//        Timer.Sample sample = reviewMetrics.startTimer();
//
//        try {
//            reviewJobStatusService.markRunning(parsedWebhook);
//
//            log.info(
//                LOG_REVIEW_STARTED,
//                parsedWebhook.repoFullName(),
//                parsedWebhook.prNumber()
//            );
//
//            DispatchResult dispatchResult = reviewProcessor.review(parsedWebhook);
//
//            if (dispatchResult.isFullySucceeded()) {
//                reviewJobStatusService.markSuccess(parsedWebhook);
//
//                reviewMetrics.recordSuccess();
//
//                log.info(
//                    LOG_REVIEW_SUCCEEDED,
//                    parsedWebhook.repoFullName(),
//                    parsedWebhook.prNumber()
//                );
//
//                return ReviewJobStatus.SUCCESS;
//            }
//
//            reviewJobStatusService.markPartialFailed(
//                parsedWebhook,
//                dispatchResult.summary()
//            );
//
//            reviewMetrics.recordPartialFailed();
//
//            log.warn(
//                "Review job partially failed - {} PR #{} {}",
//                parsedWebhook.repoFullName(),
//                parsedWebhook.prNumber(),
//                dispatchResult.summary()
//            );
//
//            return ReviewJobStatus.PARTIAL_FAILED;
//
//        } catch (Exception e) {
//            reviewMetrics.recordFailed();
//
//            reviewJobStatusService.markFailed(parsedWebhook, e);
//
//            log.error(
//                LOG_REVIEW_FAILED,
//                parsedWebhook.repoFullName(),
//                parsedWebhook.prNumber(),
//                e
//            );
//
//            return ReviewJobStatus.FAILED;
//
//        } finally {
//            reviewMetrics.stopTimer(sample);
//        }
//    }

    public ReviewJobStatus review(ReviewJob job) {
        PullRequestWebhook parsedWebhook = job.webhook();

        Timer.Sample simple = reviewMetrics.startTimer();

        try {
            reviewJobStatusService.markJobRunning(job);

            DispatchResult dispatchResult = reviewProcessor.review(parsedWebhook);

            if (dispatchResult.isFullySucceeded()) {
                reviewJobStatusService.markJobSuccess(job);
                reviewMetrics.recordSuccess();

                return ReviewJobStatus.SUCCESS;
            }

            reviewJobStatusService.markJobPartialFailed(job, dispatchResult.summary());

            reviewMetrics.recordPartialFailed();

            return ReviewJobStatus.PARTIAL_FAILED;

        } catch (Exception e) {

            reviewMetrics.recordFailed();
            reviewJobStatusService.markJobFailed(job, e);

            return ReviewJobStatus.FAILED;

        } finally {
            reviewMetrics.stopTimer(simple);
        }
    }
}