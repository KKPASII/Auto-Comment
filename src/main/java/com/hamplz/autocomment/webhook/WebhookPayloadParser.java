package com.hamplz.autocomment.webhook;

import com.fasterxml.jackson.databind.JsonNode;
import com.hamplz.autocomment.webhook.dto.PullRequestAction;
import com.hamplz.autocomment.webhook.dto.PullRequestWebhook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class WebhookPayloadParser {

    private static final Logger log = LoggerFactory.getLogger(WebhookPayloadParser.class);

    public PullRequestWebhook parse(JsonNode webhookPayload) {
        PullRequestAction action = PullRequestAction.from(webhookPayload.path("action").asText());
        int prNumber = webhookPayload.path("number").asInt();

        JsonNode pr = webhookPayload.path("pull_request");
        if (pr.isMissingNode()) {
            return new PullRequestWebhook(
                action,
                prNumber,
                null,
                null,
                null,
                null,
                null,
                null,
                getChangedLabel(webhookPayload)
            );
        }

        String title = pr.path("title").asText();
        String diffUrl = pr.path("diff_url").asText();
        String headRef = pr.path("head").path("ref").asText();
        String headSha = pr.path("head").path("sha").asText();
        String baseSha = pr.path("base").path("sha").asText();
        String repoFullName = webhookPayload.path("repository").path("full_name").asText();
        String changedLabel = getChangedLabel(webhookPayload);

        log.info("action = {}", action);
        log.info("prNumber = {}", prNumber);
        log.info("title = {}", title);
        log.info("repoFullName = {}", repoFullName);
        log.info("diffUrl = {}", diffUrl);
        log.info("headRef = {}", headRef);
        log.info("headSha = {}", headSha);
        log.info("changedLabel = {}", changedLabel);

        return new PullRequestWebhook(
            action,
            prNumber,
            title,
            diffUrl,
            headRef,
            headSha,
            baseSha,
            repoFullName,
            changedLabel
        );
    }

    private List<String> getLabels(JsonNode pullRequest) {
        JsonNode labelsNode = pullRequest.path("labels");
        if (!labelsNode.isArray()) {
            return List.of();
        }

        List<String> labels = new ArrayList<>();
        for (JsonNode labelNode : labelsNode) {
            String label = labelNode.path("name").asText();
            if (!label.isBlank()) {
                labels.add(label);
            }
        }
        return labels;
    }

    private String getChangedLabel(JsonNode webhookPayload) {
        String changedLabel = webhookPayload.path("label").path("name").asText();
        return changedLabel.isBlank() ? null : changedLabel;
    }
}
