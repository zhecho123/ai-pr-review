package com.codereview.agent.service;

public class GitPullRequest {

    private final String owner;
    private final String repository;
    private final String pullNumber;

    public GitPullRequest(String owner, String repository, String pullNumber) {
        this.owner = owner;
        this.repository = repository;
        this.pullNumber = pullNumber;
    }

    public String getOwner() {
        return owner;
    }

    public String getRepository() {
        return repository;
    }

    public String getPullNumber() {
        return pullNumber;
    }

    public String getCloneUrl() {
        return "https://github.com/" + owner + "/" + repository + ".git";
    }

    public String displayName() {
        return owner + "/" + repository + "#" + pullNumber;
    }
}
