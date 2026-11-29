package com.hamplz.autocomment.webhook.dto;

public record PullRequestWebhook(
    PullRequestAction action,
    int prNumber,
    String title,
    String diffUrl,
    String headRef,
    String headSha,
    String baseSha,
    String repoFullName,
    String changedLabel
) {}
