package com.codereview.agent.model;

import java.util.ArrayList;
import java.util.List;

public class ReviewResult {

    private String summary;
    private List<ReviewFinding> findings = new ArrayList<>();

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public List<ReviewFinding> getFindings() {
        return findings;
    }

    public void setFindings(List<ReviewFinding> findings) {
        this.findings = findings;
    }
}
