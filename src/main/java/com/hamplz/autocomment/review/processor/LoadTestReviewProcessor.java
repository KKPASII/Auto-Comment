package com.hamplz.autocomment.review.processor;

import com.hamplz.autocomment.job.queue.ReviewJob;
import com.hamplz.autocomment.review.dispatch.DispatchResult;
import com.hamplz.autocomment.review.dispatch.DispatchTaskResult;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("loadtest")
public class LoadTestReviewProcessor implements ReviewProcessor {

    @Override
    public DispatchResult review(ReviewJob job) {
        return new DispatchResult(
            DispatchTaskResult.success(),
            DispatchTaskResult.success()
        );
    }
}