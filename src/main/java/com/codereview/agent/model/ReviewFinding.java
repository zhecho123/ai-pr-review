package com.codereview.agent.model;

public class ReviewFinding {

    private RiskLevel riskLevel;
    private String filePath;
    private String title;
    private String description;
    private String suggestion;

    public ReviewFinding() {
    }

    public ReviewFinding(RiskLevel riskLevel, String filePath, String title, String description, String suggestion) {
        this.riskLevel = riskLevel;
        this.filePath = filePath;
        this.title = title;
        this.description = description;
        this.suggestion = suggestion;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public void setSuggestion(String suggestion) {
        this.suggestion = suggestion;
    }
}
