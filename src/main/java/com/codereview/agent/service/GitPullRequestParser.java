package com.codereview.agent.service;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;

@Component
public class GitPullRequestParser {

    public GitPullRequest parse(String pullRequestUrl) {
        if (!StringUtils.hasText(pullRequestUrl)) {
            throw new IllegalArgumentException("pull request url must not be blank");
        }

        try {
            URI uri = URI.create(pullRequestUrl.trim());
            String host = uri.getHost();
            if (host == null || !host.equalsIgnoreCase("github.com")) {
                throw new IllegalArgumentException("only GitHub pull request URLs are supported now");
            }

            String[] parts = uri.getPath().split("/");
            if (parts.length < 5 || !"pull".equals(parts[3])) {
                throw new IllegalArgumentException("invalid GitHub pull request URL");
            }

            String owner = parts[1];
            String repository = parts[2];
            String pullNumber = parts[4];
            if (!StringUtils.hasText(owner) || !StringUtils.hasText(repository) || !pullNumber.matches("\\d+")) {
                throw new IllegalArgumentException("invalid GitHub pull request URL");
            }
            return new GitPullRequest(owner, repository, pullNumber);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("invalid GitHub pull request URL", ex);
        }
    }
}
