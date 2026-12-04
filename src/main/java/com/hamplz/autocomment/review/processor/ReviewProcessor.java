package com.hamplz.autocomment.review.processor;

import com.hamplz.autocomment.review.dispatch.DispatchResult;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;

public interface ReviewProcessor {
    DispatchResult review(PullRequestWebhook webhook);
}
