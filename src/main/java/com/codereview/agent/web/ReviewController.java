package com.codereview.agent.web;

import com.codereview.agent.model.ReviewTask;
import com.codereview.agent.service.ReviewTaskService;
import com.codereview.agent.web.dto.CreatePullRequestReviewRequest;
import com.codereview.agent.web.dto.CreateReviewRequest;
import com.codereview.agent.web.dto.CreateReviewResponse;
import com.codereview.agent.web.dto.CreateSnippetReviewRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewTaskService reviewTaskService;

    public ReviewController(ReviewTaskService reviewTaskService) {
        this.reviewTaskService = reviewTaskService;
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Collections.singletonMap("status", "UP");
    }

    @PostMapping("/reviews")
    public CreateReviewResponse createReview(@Valid @RequestBody CreateReviewRequest request) {
        return new CreateReviewResponse(reviewTaskService.submitRepositoryReview(request));
    }

    @PostMapping("/reviews/pull-request")
    public CreateReviewResponse createPullRequestReview(@Valid @RequestBody CreatePullRequestReviewRequest request) {
        return new CreateReviewResponse(reviewTaskService.submitPullRequestReview(request));
    }

    @PostMapping("/reviews/snippet")
    public CreateReviewResponse createSnippetReview(@Valid @RequestBody CreateSnippetReviewRequest request) {
        return new CreateReviewResponse(reviewTaskService.submitSnippetReview(request));
    }

    @GetMapping("/reviews/{taskId}")
    public ReviewTask getReview(@PathVariable String taskId) {
        return reviewTaskService.getTask(taskId);
    }

    @GetMapping("/reviews")
    public List<ReviewTask> listReviews() {
        return reviewTaskService.listTasks();
    }
}
