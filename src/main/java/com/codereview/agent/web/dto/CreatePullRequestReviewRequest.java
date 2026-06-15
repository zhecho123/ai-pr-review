package com.codereview.agent.web.dto;

import com.codereview.agent.model.ReviewMode;

import javax.validation.constraints.NotBlank;

public class CreatePullRequestReviewRequest {

    @NotBlank
    private String pullRequestUrl;
    private ReviewMode mode = ReviewMode.GENERAL;
    private boolean commentBack = false;

    public String getPullRequestUrl() {
        return pullRequestUrl;
    }

    public void setPullRequestUrl(String pullRequestUrl) {
        this.pullRequestUrl = pullRequestUrl;
    }

    public ReviewMode getMode() {
        return mode;
    }

    public void setMode(ReviewMode mode) {
        this.mode = mode;
    }

    public boolean isCommentBack() {
        return commentBack;
    }

    public void setCommentBack(boolean commentBack) {
        this.commentBack = commentBack;
    }
}
