# CodeReview Agent

CodeReview Agent is a Spring Boot based AI code review system. It supports GitHub Pull Request review, repository diff review, and code snippet review. For PR review, the backend parses a GitHub PR URL, fetches the PR branch, generates `git diff`, sends changed code to an OpenAI-compatible model such as DeepSeek, and returns a structured review report.

This project is designed as a standalone AI Agent project for a Java backend internship resume. It complements a traditional backend project such as HeiMa DianPing: DianPing shows Redis, cache, distributed locks, and high concurrency; CodeReview Agent shows AI application engineering, async tasks, Git tooling, model integration, and structured result parsing.

## Features

- GitHub Pull Request review by PR URL
- Repository diff review with `repoUrl`, `baseRef`, and `compareRef`
- Local Git repository path review for offline demos
- Code snippet review for quick testing
- Async review task creation and status polling
- Git clone and diff generation through Git CLI
- PR branch fetching through `refs/pull/{id}/head`
- Optional GitHub PR comment write-back
- DeepSeek/OpenAI-compatible model integration
- Local rule-based fallback when no API key is configured
- Structured JSON result parsing into risk cards
- Review history list in the frontend
- Two review modes: Standard Review and Semantic Correctness Review

## Tech Stack

- Java 8
- Spring Boot 2.7
- Spring MVC
- Validation
- Git CLI
- DeepSeek / OpenAI-compatible Chat Completions API

## Run

Start the project with Maven:

```bash
mvn spring-boot:run
```

Open the web UI:

```text
http://localhost:8088/
```

Health check:

```bash
curl http://localhost:8088/api/health
```

## Interview Demo Flow

For a local interview demo, initialize this project as a Git repository and create at least two commits.
Then use Repository Diff mode with the local project path:

```text
repoUrl: C:\Users\32554\Desktop\agent
baseRef: HEAD~1
compareRef: HEAD
```

The backend will run `git diff HEAD~1..HEAD`, extract the changed code, submit only the diff context to the model, and return a structured review report.

## DeepSeek Config

The project root contains a local private config file:

```text
application-secret.yml
```

Put your DeepSeek API key there and restart the application:

```yaml
agent:
  model:
    provider: deepseek
    base-url: https://api.deepseek.com
    api-key: sk-your-deepseek-key
    model-name: deepseek-chat
```

`application-secret.yml` is ignored by Git. Do not commit your real API key.

## GitHub PR Comment Config

To comment the review summary back to a GitHub Pull Request, create a GitHub fine-grained token with repository issue/PR comment permission and configure it locally:

```yaml
agent:
  github:
    token: github_pat_your_token
```

You can also set it as an environment variable:

```text
GITHUB_TOKEN=github_pat_your_token
```

PR comment write-back is optional. If it is not enabled, the system still generates the review report in the web UI.

## API Examples

Submit GitHub Pull Request review:

```bash
curl -X POST http://localhost:8088/api/reviews/pull-request ^
  -H "Content-Type: application/json" ^
  -d "{\"pullRequestUrl\":\"https://github.com/spring-projects/spring-petclinic/pull/1234\",\"mode\":\"GENERAL\",\"commentBack\":false}"
```

Submit repository diff review:

```bash
curl -X POST http://localhost:8088/api/reviews ^
  -H "Content-Type: application/json" ^
  -d "{\"repoUrl\":\"https://github.com/octocat/Hello-World.git\",\"baseRef\":\"HEAD~1\",\"compareRef\":\"HEAD\",\"mode\":\"GENERAL\"}"
```

You can also pass a local Git repository path as `repoUrl`, for example `C:\\Users\\you\\Desktop\\my-project`. This is useful when GitHub clone is slow or blocked.

Submit snippet review:

```bash
curl -X POST http://localhost:8088/api/reviews/snippet ^
  -H "Content-Type: application/json" ^
  -d "{\"filePath\":\"Demo.java\",\"mode\":\"SECURITY\",\"code\":\"public class Demo { String password = \\\"123456\\\"; }\"}"
```

Query task:

```bash
curl http://localhost:8088/api/reviews/{taskId}
```

## Resume Version

**PullRequest Review Agent: AI-powered code review system**

Built an intelligent code review system based on Spring Boot and DeepSeek API. The system supports GitHub PR review, repository diff review, and code snippet review. It asynchronously creates review tasks, parses PR links or Git diff, calls a large language model, and generates a structured review report with risk levels, issue descriptions, file paths, and fix suggestions. The project also supports review history, local rule-based fallback, and OpenAI-compatible model switching.

Highlights:

- Designed an async review workflow. The submit API returns `taskId` immediately, while backend workers execute Git clone, diff parsing, and model calls.
- Encapsulated GitHub PR parsing and Git diff generation to convert PR changes into model-readable context, avoiding manual code copy.
- Designed `AiReviewClient` abstraction to support local rule review and DeepSeek/OpenAI-compatible model switching.
- Used prompt constraints and JSON parsing to transform model output into structured issue cards.
- Added Semantic Correctness Review mode to make the model infer code intent, simulate boundary inputs, and check loop/index/state transitions before producing findings.
- Reserved extension points for MySQL persistence, Redis task cache, RabbitMQ queueing, and GitHub webhook PR auto-comment.
- Supports optional PR comment write-back through GitHub Issues Comments API, closing the loop from PR diff review to developer feedback.

## Next Steps

- Persist review tasks and findings in MySQL
- Cache task status in Redis
- Replace local thread pool with RabbitMQ
- Add GitHub/Gitee webhook support and PR comment write-back
- Add RAG with Java development guidelines and team coding standards
