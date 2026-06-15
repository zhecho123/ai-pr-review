package com.codereview.agent.web.dto;

public class CreateReviewResponse {

    private String taskId;

    public CreateReviewResponse(String taskId) {
        this.taskId = taskId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
}
