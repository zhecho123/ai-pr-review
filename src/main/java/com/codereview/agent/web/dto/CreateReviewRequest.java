package com.codereview.agent.web.dto;

import com.codereview.agent.model.ReviewMode;

import javax.validation.constraints.NotBlank;

public class CreateReviewRequest {

    @NotBlank
    private String repoUrl;
    private String baseRef = "main";
    private String compareRef = "HEAD";
    private ReviewMode mode = ReviewMode.GENERAL;

    public String getRepoUrl() {
        return repoUrl;
    }

    public void setRepoUrl(String repoUrl) {
        this.repoUrl = repoUrl;
    }

    public String getBaseRef() {
        return baseRef;
    }

    public void setBaseRef(String baseRef) {
        this.baseRef = baseRef;
    }

    public String getCompareRef() {
        return compareRef;
    }

    public void setCompareRef(String compareRef) {
        this.compareRef = compareRef;
    }

    public ReviewMode getMode() {
        return mode;
    }

    public void setMode(ReviewMode mode) {
        this.mode = mode;
    }
}
