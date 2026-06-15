package com.codereview.agent.service;

import com.codereview.agent.ai.AiReviewClient;
import com.codereview.agent.model.ReviewResult;
import com.codereview.agent.model.ReviewStatus;
import com.codereview.agent.model.ReviewTask;
import com.codereview.agent.web.dto.CreateReviewRequest;
import com.codereview.agent.web.dto.CreatePullRequestReviewRequest;
import com.codereview.agent.web.dto.CreateSnippetReviewRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class ReviewTaskService {

    private final ConcurrentHashMap<String, ReviewTask> tasks = new ConcurrentHashMap<>();
    private final Executor reviewExecutor;
    private final GitDiffService gitDiffService;
    private final GitPullRequestParser gitPullRequestParser;
    private final GitHubPrCommentService gitHubPrCommentService;
    private final AiReviewClient aiReviewClient;

    public ReviewTaskService(@Qualifier("reviewExecutor") Executor reviewExecutor,
                             GitDiffService gitDiffService,
                             GitPullRequestParser gitPullRequestParser,
                             GitHubPrCommentService gitHubPrCommentService,
                             AiReviewClient aiReviewClient) {
        this.reviewExecutor = reviewExecutor;
        this.gitDiffService = gitDiffService;
        this.gitPullRequestParser = gitPullRequestParser;
        this.gitHubPrCommentService = gitHubPrCommentService;
        this.aiReviewClient = aiReviewClient;
    }

    public String submitRepositoryReview(CreateReviewRequest request) {
        ReviewTask task = newTask(request.getRepoUrl(), request.getBaseRef(), request.getCompareRef(), request.getMode());
        tasks.put(task.getId(), task);
        reviewExecutor.execute(new Runnable() {
            @Override
            public void run() {
                runRepositoryReview(task);
            }
        });
        return task.getId();
    }

    public String submitPullRequestReview(CreatePullRequestReviewRequest request) {
        GitPullRequest pullRequest = gitPullRequestParser.parse(request.getPullRequestUrl());
        ReviewTask task = newTask("github-pr://" + pullRequest.displayName(),
                "default branch", "PR #" + pullRequest.getPullNumber(), request.getMode());
        task.setCommentBackRequested(request.isCommentBack());
        task.setCommentBackStatus(request.isCommentBack() ? "PENDING" : "SKIPPED");
        tasks.put(task.getId(), task);
        reviewExecutor.execute(new Runnable() {
            @Override
            public void run() {
                runPullRequestReview(task, pullRequest, request.isCommentBack());
            }
        });
        return task.getId();
    }

    public String submitSnippetReview(CreateSnippetReviewRequest request) {
        ReviewTask task = newTask("snippet://" + request.getFilePath(), "-", "-", request.getMode());
        tasks.put(task.getId(), task);
        reviewExecutor.execute(new Runnable() {
            @Override
            public void run() {
                runSnippetReview(task, request);
            }
        });
        return task.getId();
    }

    public ReviewTask getTask(String taskId) {
        ReviewTask task = tasks.get(taskId);
        if (task == null) {
            throw new ResponseStatusException(NOT_FOUND, "review task not found");
        }
        return task;
    }

    public List<ReviewTask> listTasks() {
        List<ReviewTask> result = new ArrayList<>(tasks.values());
        result.sort(Comparator.comparing(ReviewTask::getCreatedAt).reversed());
        return result;
    }

    private ReviewTask newTask(String repoUrl, String baseRef, String compareRef, com.codereview.agent.model.ReviewMode mode) {
        LocalDateTime now = LocalDateTime.now();
        ReviewTask task = new ReviewTask();
        task.setId(UUID.randomUUID().toString());
        task.setStatus(ReviewStatus.PENDING);
        task.setRepoUrl(repoUrl);
        task.setBaseRef(baseRef);
        task.setCompareRef(compareRef);
        task.setMode(mode);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        return task;
    }

    private void runRepositoryReview(ReviewTask task) {
        try {
            markRunning(task);
            String diff = gitDiffService.loadDiff(task.getRepoUrl(), task.getBaseRef(), task.getCompareRef());
            ReviewResult result = aiReviewClient.reviewDiff(diff, task.getMode());
            markSuccess(task, result);
        } catch (Exception ex) {
            markFailed(task, ex.getMessage());
        }
    }

    private void runPullRequestReview(ReviewTask task, GitPullRequest pullRequest, boolean commentBack) {
        try {
            markRunning(task);
            String diff = gitDiffService.loadPullRequestDiff(pullRequest);
            ReviewResult result = aiReviewClient.reviewDiff(diff, task.getMode());
            if (commentBack) {
                task.setCommentBackStatus("RUNNING");
                try {
                    String commentUrl = gitHubPrCommentService.postReviewComment(pullRequest, result, task.getId());
                    task.setGithubCommentUrl(commentUrl);
                    task.setCommentBackStatus("SUCCESS");
                } catch (Exception ex) {
                    task.setCommentBackStatus("FAILED: " + ex.getMessage());
                }
            }
            markSuccess(task, result);
        } catch (Exception ex) {
            markFailed(task, ex.getMessage());
        }
    }

    private void runSnippetReview(ReviewTask task, CreateSnippetReviewRequest request) {
        try {
            markRunning(task);
            String diff = "diff --git a/" + request.getFilePath() + " b/" + request.getFilePath() + "\n"
                    + "+++ b/" + request.getFilePath() + "\n"
                    + request.getCode();
            ReviewResult result = aiReviewClient.reviewDiff(diff, request.getMode());
            markSuccess(task, result);
        } catch (Exception ex) {
            markFailed(task, ex.getMessage());
        }
    }

    private void markRunning(ReviewTask task) {
        task.setStatus(ReviewStatus.RUNNING);
        task.setUpdatedAt(LocalDateTime.now());
    }

    private void markSuccess(ReviewTask task, ReviewResult result) {
        task.setStatus(ReviewStatus.SUCCESS);
        task.setResult(result);
        task.setUpdatedAt(LocalDateTime.now());
    }

    private void markFailed(ReviewTask task, String message) {
        task.setStatus(ReviewStatus.FAILED);
        task.setErrorMessage(message);
        task.setUpdatedAt(LocalDateTime.now());
    }
}
