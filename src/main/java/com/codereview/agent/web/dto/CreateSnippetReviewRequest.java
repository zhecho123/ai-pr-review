package com.codereview.agent.web.dto;

import com.codereview.agent.model.ReviewMode;

import javax.validation.constraints.NotBlank;

public class CreateSnippetReviewRequest {

    @NotBlank
    private String code;
    private String filePath = "Snippet.java";
    private ReviewMode mode = ReviewMode.GENERAL;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public ReviewMode getMode() {
        return mode;
    }

    public void setMode(ReviewMode mode) {
        this.mode = mode;
    }
}
