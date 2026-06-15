package com.codereview.agent.model;

import java.time.LocalDateTime;

public class ReviewTask {

    private String id;
    private ReviewStatus status;
    private String repoUrl;
    private String baseRef;
    private String compareRef;
    private ReviewMode mode;
    private String errorMessage;
    private ReviewResult result;
    private boolean commentBackRequested;
    private String commentBackStatus;
    private String githubCommentUrl;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public ReviewStatus getStatus() {
        return status;
    }

    public void setStatus(ReviewStatus status) {
        this.status = status;
    }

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

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public ReviewResult getResult() {
        return result;
    }

    public void setResult(ReviewResult result) {
        this.result = result;
    }

    public boolean isCommentBackRequested() {
        return commentBackRequested;
    }

    public void setCommentBackRequested(boolean commentBackRequested) {
        this.commentBackRequested = commentBackRequested;
    }

    public String getCommentBackStatus() {
        return commentBackStatus;
    }

    public void setCommentBackStatus(String commentBackStatus) {
        this.commentBackStatus = commentBackStatus;
    }

    public String getGithubCommentUrl() {
        return githubCommentUrl;
    }

    public void setGithubCommentUrl(String githubCommentUrl) {
        this.githubCommentUrl = githubCommentUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
