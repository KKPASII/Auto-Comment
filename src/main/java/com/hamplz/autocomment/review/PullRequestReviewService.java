package com.hamplz.autocomment.review;

import com.hamplz.autocomment.github.service.GithubDiffService;
import com.hamplz.autocomment.job.progress.ReviewJobProgressService;
import com.hamplz.autocomment.job.queue.ReviewJob;
import com.hamplz.autocomment.openai.GptReviewService;
import com.hamplz.autocomment.review.dispatch.AsyncResultDispatchService;
import com.hamplz.autocomment.review.dispatch.DispatchResult;
import com.hamplz.autocomment.review.dispatch.DispatchTaskResult;
import com.hamplz.autocomment.review.processor.ReviewProcessor;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import io.netty.util.concurrent.CompleteFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

@Service
@Profile("!loadtest")
public class PullRequestReviewService implements ReviewProcessor {

    private static final Logger log = LoggerFactory.getLogger(PullRequestReviewService.class);

    private final GithubDiffService githubDiffService;
    private final GptReviewService gptReviewService;
    private final AsyncResultDispatchService asyncResultDispatchService;
    private final ReviewCheckpointService reviewCheckpointService;
    private final ReviewJobProgressService reviewJobProgressService;

    public PullRequestReviewService(GithubDiffService githubDiffService, GptReviewService gptReviewService, AsyncResultDispatchService asyncResultDispatchService, ReviewCheckpointService reviewCheckpointService, ReviewJobProgressService reviewJobProgressService) {
        this.githubDiffService = githubDiffService;
        this.gptReviewService = gptReviewService;
        this.asyncResultDispatchService = asyncResultDispatchService;
        this.reviewCheckpointService = reviewCheckpointService;
        this.reviewJobProgressService = reviewJobProgressService;
    }

    @Override
    public DispatchResult review(ReviewJob job) {

        PullRequestWebhook webhook = job.webhook();

        log.info(
            "리뷰 시작 - {} PR #{}",
            webhook.repoFullName(),
            webhook.prNumber()
        );

        String reviewComment = reviewJobProgressService
            .getReviewContent(job.jobId())
            .orElseGet(() -> generateAndSaveReview(job));

        Supplier<CompletableFuture<DispatchTaskResult>> commentTask =
            () -> {
                if (reviewJobProgressService.isCommentSuccess(job.jobId())) {
                    return CompletableFuture.completedFuture(
                        DispatchTaskResult.success()
                    );
                }

                return asyncResultDispatchService.commentAsync(
                    webhook.repoFullName(),
                    webhook.prNumber(),
                    reviewComment
                ).thenApply(result -> {
                    if (result.succeeded()) {
                        reviewJobProgressService.markCommentSucceeded(job.jobId());
                    }
                    return result;
                });
            };

        Supplier<CompletableFuture<DispatchTaskResult>> saveReviewTask =
            () -> {
            if (reviewJobProgressService.isSaveReviewStatus(job.jobId())) {
                return CompletableFuture.completedFuture(
                    DispatchTaskResult.success()
                );
            }

            return asyncResultDispatchService.saveReviewAsync(
                webhook.repoFullName(),
                webhook.prNumber(),
                webhook.title(),
                webhook.action().getAction(),
                reviewComment
            ).thenApply(result -> {
                if (result.succeeded()) {
                    reviewJobProgressService.markSaveReviewSucceeded(job.jobId());
                }

                return result;
            });

            };

        DispatchResult dispatchResult =
            dispatchInParallel(commentTask, saveReviewTask);

        if (!dispatchResult.isFullySucceeded()) {
            log.warn(
                "리뷰 결과 처리 일부 실패 - {} PR #{} {}",
                webhook.repoFullName(),
                webhook.prNumber(),
                dispatchResult.summary()
            );

            dispatchResult = retryFailedDispatchTasks(
                dispatchResult,
                commentTask,
                saveReviewTask
            );
        }

        if (dispatchResult.isFullySucceeded()) {
            reviewCheckpointService.saveLastReviewedSha(webhook);
        }

        log.info(
            "리뷰 완료 - {} PR #{} {}",
            webhook.repoFullName(),
            webhook.prNumber(),
            dispatchResult.summary()
        );

        return dispatchResult;
    }

    DispatchResult dispatchInParallel(
        Supplier<CompletableFuture<DispatchTaskResult>> commentTask,
        Supplier<CompletableFuture<DispatchTaskResult>> saveReviewTask
    ) {
        CompletableFuture<DispatchTaskResult> commentFuture = commentTask.get();
        CompletableFuture<DispatchTaskResult> saveReviewFuture = saveReviewTask.get();

        return new DispatchResult(
            commentFuture.join(),
            saveReviewFuture.join()
        );
    }

    DispatchResult retryFailedDispatchTasks(
        DispatchResult previousResult,
        Supplier<CompletableFuture<DispatchTaskResult>> commentTask,
        Supplier<CompletableFuture<DispatchTaskResult>> saveReviewTask

    ) {
        Supplier<CompletableFuture<DispatchTaskResult>> commentRetryTask =
            previousResult.commentResult().succeeded()
                ? () -> CompletableFuture.completedFuture(
                previousResult.commentResult()
            )
                : commentTask;

        Supplier<CompletableFuture<DispatchTaskResult>> saveReviewRetryTask =
            previousResult.saveReviewResult().succeeded()
                ? () -> CompletableFuture.completedFuture(
                previousResult.saveReviewResult()
            )
                : saveReviewTask;

        return dispatchInParallel(
            commentRetryTask,
            saveReviewRetryTask
        );
    }

    private String generateAndSaveReview(ReviewJob job) {

        PullRequestWebhook webhook = job.webhook();

        String fromSha = reviewCheckpointService
            .getLastReviewedSha(webhook)
            .orElse(webhook.baseSha());

        String toSha = webhook.headSha();

        String diffContent = githubDiffService.getCompareDiff(
            webhook.repoFullName(),
            fromSha,
            toSha
        );

        String reviewComment = gptReviewService.generateReview(diffContent);

        reviewJobProgressService.saveReviewContent(
            job.jobId(),
            fromSha,
            toSha,
            reviewComment
        );

        return reviewComment;
    }
}