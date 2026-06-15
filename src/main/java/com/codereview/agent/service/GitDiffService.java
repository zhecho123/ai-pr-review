package com.codereview.agent.service;

import com.codereview.agent.config.AgentProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class GitDiffService {

    private final AgentProperties properties;

    public GitDiffService(AgentProperties properties) {
        this.properties = properties;
    }

    public String loadDiff(String repoUrl, String baseRef, String compareRef) throws Exception {
        Path workspace = new File(properties.getWorkspaceDir()).toPath();
        Files.createDirectories(workspace);

        File localRepo = new File(repoUrl);
        if (localRepo.exists() && localRepo.isDirectory()) {
            return loadLocalDiff(localRepo, baseRef, compareRef);
        }

        Path repoPath = workspace.resolve("repo-" + UUID.randomUUID());
        runCommand(workspace.toFile(), "git", "clone", "--depth", "5", repoUrl, repoPath.toString());

        String base = StringUtils.hasText(baseRef) ? baseRef : "main";
        String compare = StringUtils.hasText(compareRef) ? compareRef : "HEAD";
        String diff = runCommand(repoPath.toFile(), "git", "diff", base + ".." + compare);
        if (!StringUtils.hasText(diff)) {
            diff = runCommand(repoPath.toFile(), "git", "show", "--format=", "--no-ext-diff", compare);
        }
        return truncate(diff);
    }

    public String loadPullRequestDiff(GitPullRequest pullRequest) throws Exception {
        Path workspace = new File(properties.getWorkspaceDir()).toPath();
        Files.createDirectories(workspace);

        Path repoPath = workspace.resolve("pr-" + pullRequest.getOwner() + "-"
                + pullRequest.getRepository() + "-" + pullRequest.getPullNumber() + "-" + UUID.randomUUID());
        runCommand(workspace.toFile(), "git", "clone", "--depth", "20", pullRequest.getCloneUrl(), repoPath.toString());

        String prBranch = "pr-" + pullRequest.getPullNumber();
        runCommand(repoPath.toFile(), "git", "fetch", "origin",
                "pull/" + pullRequest.getPullNumber() + "/head:" + prBranch);

        String defaultBranch = loadDefaultBranch(repoPath.toFile());
        String diff;
        try {
            diff = runCommand(repoPath.toFile(), "git", "diff", "--no-ext-diff", defaultBranch + "..." + prBranch);
        } catch (IllegalStateException ex) {
            diff = runCommand(repoPath.toFile(), "git", "diff", "--no-ext-diff", defaultBranch + ".." + prBranch);
        }
        if (!StringUtils.hasText(diff)) {
            diff = runCommand(repoPath.toFile(), "git", "show", "--format=", "--no-ext-diff", prBranch);
        }
        return truncate("GitHub Pull Request: " + pullRequest.displayName()
                + "\nBase branch: " + defaultBranch
                + "\nCompare branch: " + prBranch
                + "\n\n" + diff);
    }

    private String loadLocalDiff(File repoPath, String baseRef, String compareRef) throws Exception {
        String base = StringUtils.hasText(baseRef) ? baseRef : "HEAD~1";
        String compare = StringUtils.hasText(compareRef) ? compareRef : "HEAD";
        String diff = runCommand(repoPath, "git", "diff", base + ".." + compare);
        if (!StringUtils.hasText(diff)) {
            diff = runCommand(repoPath, "git", "show", "--format=", "--no-ext-diff", compare);
        }
        return truncate(diff);
    }

    private String loadDefaultBranch(File repoPath) throws Exception {
        String branch = runCommand(repoPath, "git", "symbolic-ref", "--short", "refs/remotes/origin/HEAD").trim();
        if (branch.startsWith("origin/")) {
            return branch;
        }
        return "origin/" + branch;
    }

    private String truncate(String diff) {
        int limit = properties.getMaxDiffChars();
        if (diff == null || diff.length() <= limit) {
            return diff;
        }
        return diff.substring(0, limit) + "\n\n[diff truncated because it exceeded " + limit + " characters]";
    }

    private String runCommand(File directory, String... command) throws Exception {
        ProcessBuilder processBuilder = new ProcessBuilder(command);
        processBuilder.directory(directory);
        processBuilder.redirectErrorStream(true);
        Process process = processBuilder.start();

        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
            }
        }

        int exitCode = process.waitFor();
        String output = String.join("\n", lines);
        if (exitCode != 0) {
            throw new IllegalStateException("command failed: " + String.join(" ", command) + "\n" + output);
        }
        return output;
    }
}
