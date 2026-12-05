package com.hamplz.autocomment.review;

import com.hamplz.autocomment.github.service.GithubDiffService;
import com.hamplz.autocomment.job.progress.ReviewJobProgressService;
import com.hamplz.autocomment.job.queue.ReviewJob;
import com.hamplz.autocomment.openai.GptReviewService;
import com.hamplz.autocomment.review.dispatch.AsyncResultDispatchService;
import com.hamplz.autocomment.review.dispatch.DispatchResult;
import com.hamplz.autocomment.review.dispatch.DispatchTaskResult;
import com.hamplz.autocomment.webhook.dto.PullRequestAction;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PullRequestReviewServiceTest {

    @Mock
    private GithubDiffService githubDiffService;

    @Mock
    private GptReviewService gptReviewService;

    @Mock
    private AsyncResultDispatchService asyncResultDispatchService;

    @Mock
    private ReviewCheckpointService reviewCheckpointService;

    @Mock
    private ReviewJobProgressService reviewJobProgressService;

    private PullRequestReviewService pullRequestReviewService;

    @BeforeEach
    void setUp() {
        pullRequestReviewService =
            new PullRequestReviewService(
                githubDiffService,
                gptReviewService,
                asyncResultDispatchService,
                reviewCheckpointService,
                reviewJobProgressService
            );
    }

    @Test
    void 리뷰파일만_실패하면_comment는_retry하지_않고_리뷰파일만_retry한다() {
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
            ),
            CompletableFuture.completedFuture(
                DispatchTaskResult.success()
            )
        );

        // when
        DispatchResult result =
            pullRequestReviewService.review(job);

        // then
        verify(
            asyncResultDispatchService,
            times(1)
        ).commentAsync(
            anyString(),
            anyInt(),
            anyString()
        );

        verify(
            asyncResultDispatchService,
            times(2)
        ).saveReviewAsync(
            anyString(),
            anyInt(),
            anyString(),
            anyString(),
            anyString()
        );

        assertTrue(
            result.isFullySucceeded()
        );

        assertTrue(result.isFullySucceeded());

        verify(reviewCheckpointService)
            .saveLastReviewedSha(webhook);
    }

    @Test
    void comment만_실패하면_리뷰파일은_retry하지_않고_comment만_retry한다() {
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
                DispatchTaskResult.failure(
                    new RuntimeException("댓글 등록 실패")
                )
            ),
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
                DispatchTaskResult.success()
            )
        );

        // when
        DispatchResult result =
            pullRequestReviewService.review(job);

        // then
        verify(
            asyncResultDispatchService,
            times(2)
        ).commentAsync(
            anyString(),
            anyInt(),
            anyString()
        );

        verify(
            asyncResultDispatchService,
            times(1)
        ).saveReviewAsync(
            anyString(),
            anyInt(),
            anyString(),
            anyString(),
            anyString()
        );

        assertTrue(
            result.isFullySucceeded()
        );

        assertTrue(result.isFullySucceeded());

        verify(reviewCheckpointService)
            .saveLastReviewedSha(webhook);
    }

    @Test
    void 리뷰파일이_retry까지_실패하면_최종결과도_실패한다() {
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
                    new RuntimeException("1차 실패")
                )
            ),
            CompletableFuture.completedFuture(
                DispatchTaskResult.failure(
                    new RuntimeException("retry 실패")
                )
            )
        );

        DispatchResult result =
            pullRequestReviewService.review(job);

        verify(asyncResultDispatchService, times(1))
            .commentAsync(
                anyString(),
                anyInt(),
                anyString()
            );

        verify(asyncResultDispatchService, times(2))
            .saveReviewAsync(
                anyString(),
                anyInt(),
                anyString(),
                anyString(),
                anyString()
            );

        assertFalse(result.isFullySucceeded());
    }

    @Test
    void 첫_리뷰는_BaseSha부터_HeadSha까지_리뷰한다() {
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
            "test/test",
            "base123",
            "abc123"
        )).thenReturn("test diff");

        mockSuccessfulReview();

        // when
        DispatchResult result =
            pullRequestReviewService.review(job);

        // then
        verify(githubDiffService).getCompareDiff(
            "test/test",
            "base123",
            "abc123"
        );

        verify(githubDiffService, never())
            .getPullRequestDiff(anyString());

        verify(reviewCheckpointService)
            .saveLastReviewedSha(webhook);

        assertTrue(result.isFullySucceeded());
    }

    @Test
    void 이전_리뷰_SHA가_존재하면_이후_변경사항만_리뷰한다() {
        // given
        PullRequestWebhook webhook = createWebhook();

        ReviewJob job = ReviewJob.create(
            "test-delivery-id",
            webhook
        );

        when(reviewJobProgressService.getReviewContent(job.jobId()))
            .thenReturn(Optional.empty());

        String lastReviewedSha = "prev123";

        when(reviewCheckpointService.getLastReviewedSha(webhook))
            .thenReturn(Optional.of(lastReviewedSha));

        when(githubDiffService.getCompareDiff(
            "test/test",
            lastReviewedSha,
            "abc123"
        )).thenReturn("test diff");

        mockSuccessfulReview();

        // when
        DispatchResult result =
            pullRequestReviewService.review(job);

        // then
        verify(githubDiffService).getCompareDiff(
            "test/test",
            lastReviewedSha,
            "abc123"
        );

        verify(githubDiffService, never()).getCompareDiff(
            "test/test",
            "base123",
            "abc123"
        );

        verify(reviewCheckpointService)
            .saveLastReviewedSha(webhook);

        assertTrue(result.isFullySucceeded());
    }

    @Test
    void AI_리뷰_생성에_실패하면_Checkpoint를_갱신하지_않는다() {
        // given
        PullRequestWebhook webhook = createWebhook();

        ReviewJob job = ReviewJob.create(
            "test-delivery-id",
            webhook
        );

        when(reviewJobProgressService.getReviewContent(job.jobId()))
            .thenReturn(Optional.empty());

        when(reviewCheckpointService.getLastReviewedSha(webhook))
            .thenReturn(Optional.of("prev123"));

        when(githubDiffService.getCompareDiff(
            "test/test",
            "prev123",
            "abc123"
        )).thenReturn("test diff");

        when(gptReviewService.generateReview("test diff"))
            .thenThrow(new RuntimeException("OpenAI API 호출 실패"));

        // when & then
        assertThrows(
            RuntimeException.class,
            () -> pullRequestReviewService.review(job)
        );

        verify(reviewCheckpointService, never())
            .saveLastReviewedSha(webhook);

        verifyNoInteractions(asyncResultDispatchService);
    }

    @Test
    void 저장된_AI_리뷰가_있으면_외부_API를_다시_호출하지_않는다() {

        // given
        PullRequestWebhook webhook = createWebhook();

        ReviewJob job = ReviewJob.create(
            "test-delivery-id",
            webhook
        );

        when(reviewJobProgressService.getReviewContent(job.jobId()))
            .thenReturn(Optional.of("saved review"));

        when(asyncResultDispatchService.commentAsync(
            webhook.repoFullName(),
            webhook.prNumber(),
            "saved review"
        )).thenReturn(
            CompletableFuture.completedFuture(
                DispatchTaskResult.success()
            )
        );

        when(asyncResultDispatchService.saveReviewAsync(
            webhook.repoFullName(),
            webhook.prNumber(),
            webhook.title(),
            webhook.action().getAction(),
            "saved review"
        )).thenReturn(
            CompletableFuture.completedFuture(
                DispatchTaskResult.success()
            )
        );

        // when
        DispatchResult result =
            pullRequestReviewService.review(job);

        // then
        assertTrue(result.isFullySucceeded());

        verifyNoInteractions(githubDiffService);
        verifyNoInteractions(gptReviewService);

        verify(reviewJobProgressService, never())
            .saveReviewContent(
                anyString(),
                anyString(),
                anyString(),
                anyString()
            );

        verify(reviewCheckpointService)
            .saveLastReviewedSha(webhook);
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

    private void mockSuccessfulReview() {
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
                DispatchTaskResult.success()
            )
        );
    }
}
