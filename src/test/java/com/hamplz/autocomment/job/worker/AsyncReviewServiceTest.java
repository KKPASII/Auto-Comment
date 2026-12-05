package com.hamplz.autocomment.job.worker;

import com.hamplz.autocomment.github.service.GithubDiffService;
import com.hamplz.autocomment.job.progress.ReviewJobProgressService;
import com.hamplz.autocomment.job.status.ReviewJobStatusService;
import com.hamplz.autocomment.openai.GptReviewService;
import com.hamplz.autocomment.review.PullRequestReviewService;
import com.hamplz.autocomment.review.ReviewCheckpointService;
import com.hamplz.autocomment.review.dispatch.AsyncResultDispatchService;
import com.hamplz.autocomment.support.metric.ReviewMetrics;
import com.hamplz.autocomment.review.dispatch.DispatchTaskResult;
import com.hamplz.autocomment.webhook.dto.PullRequestAction;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import com.hamplz.autocomment.job.queue.ReviewJob;
import com.hamplz.autocomment.job.status.ReviewJobStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AsyncReviewServiceTest {

    @Mock
    private GithubDiffService githubDiffService;

    @Mock
    private GptReviewService gptReviewService;

    @Mock
    private AsyncResultDispatchService asyncResultDispatchService;

    @Mock
    private ReviewJobStatusService reviewJobStatusService;

    @Mock
    private ReviewMetrics reviewMetrics;

    @Mock
    private ReviewCheckpointService reviewCheckpointService;

    @Mock
    private ReviewJobProgressService reviewJobProgressService;

    private AsyncReviewService asyncReviewService;

    @BeforeEach
    void setUp() {
        PullRequestReviewService pullRequestReviewService =
            new PullRequestReviewService(
                githubDiffService,
                gptReviewService,
                asyncResultDispatchService,
                reviewCheckpointService,
                reviewJobProgressService
            );

        asyncReviewService =
            new AsyncReviewService(
                pullRequestReviewService,
                reviewJobStatusService,
                reviewMetrics
            );
    }

    @Test
    void PR코멘트나_리뷰파일저장_중_하나라도_실패하면_SUCCESS로_처리하면_안된다() {
        // given
        PullRequestWebhook webhook = createWebhook();

        ReviewJob job = ReviewJob.create(
            "test-delivery-id",
            webhook
        );

        when(reviewJobProgressService.getReviewContent(job.jobId()))
            .thenReturn(Optional.empty());

        when(reviewCheckpointService.getLastReviewedSha(webhook))
            .thenReturn(Optional.empty());

        when(githubDiffService.getCompareDiff(
            webhook.repoFullName(),
            webhook.baseSha(),
            webhook.headSha()
        )).thenReturn("test diff");

        when(gptReviewService.generateReview("test diff"))
            .thenReturn("test review");

        when(asyncResultDispatchService.commentAsync(
            anyString(),
            anyInt(),
            anyString()
        )).thenReturn(
            CompletableFuture.completedFuture(
                DispatchTaskResult.success()
            )
        );

        when(asyncResultDispatchService.saveReviewAsync(
            anyString(),
            anyInt(),
            anyString(),
            anyString(),
            anyString()
        )).thenReturn(
            CompletableFuture.completedFuture(
                DispatchTaskResult.failure(
                    new RuntimeException("리뷰 파일 저장 실패")
                )
            )
        );

        // when
        ReviewJobStatus status = asyncReviewService.review(job);

        // then
        assertEquals(ReviewJobStatus.PARTIAL_FAILED, status);

        verify(reviewJobStatusService)
            .markJobRunning(job);

        verify(reviewJobStatusService, never())
            .markJobSuccess(job);

        verify(reviewJobStatusService)
            .markJobPartialFailed(
                eq(job),
                contains("saveReview=failed")
            );

        verify(reviewMetrics, never())
            .recordSuccess();

        verify(reviewMetrics)
            .recordPartialFailed();

        verify(reviewMetrics, never())
            .recordFailed();

        verify(reviewCheckpointService, never())
            .saveLastReviewedSha(webhook);

        verify(reviewJobProgressService)
            .saveReviewContent(
                job.jobId(),
                webhook.baseSha(),
                webhook.headSha(),
                "test review"
            );
    }

    private PullRequestWebhook createWebhook() {
        return new PullRequestWebhook(
            PullRequestAction.LABELED,
            1,
            "test PR",
            "https://github.com/test/test/pull/1.diff",
            "feature/test",
            "abc123",
            "base123",
            "test/test",
            "ai-review:on"
        );
    }
}
