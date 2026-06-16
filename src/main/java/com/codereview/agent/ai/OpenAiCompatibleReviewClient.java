package com.codereview.agent.ai;

import com.codereview.agent.config.AgentProperties;
import com.codereview.agent.model.ReviewFinding;
import com.codereview.agent.model.ReviewMode;
import com.codereview.agent.model.ReviewResult;
import com.codereview.agent.model.RiskLevel;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OpenAiCompatibleReviewClient implements AiReviewClient {

    private static final int MAX_SUMMARY_LENGTH = 180;
    private static final int MAX_DESCRIPTION_LENGTH = 260;
    private static final int MAX_SUGGESTION_LENGTH = 220;
    private static final int MAX_FINDINGS = 8;

    private final RestTemplate restTemplate;
    private final AgentProperties.Model model;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public OpenAiCompatibleReviewClient(RestTemplate restTemplate, AgentProperties.Model model) {
        this.restTemplate = restTemplate;
        this.model = model;
    }

    @Override
    public ReviewResult reviewDiff(String diff, ReviewMode mode) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", model.getModelName());
        body.put("temperature", 0.2);
        body.put("max_tokens", 1200);
        body.put("messages", buildMessages(diff, mode));
        body.put("response_format", jsonObjectResponseFormat());

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(model.getApiKey());

        Map response = restTemplate.postForObject(
                trimRightSlash(model.getBaseUrl()) + "/v1/chat/completions",
                new HttpEntity<>(body, headers),
                Map.class
        );

        String content = extractContent(response);
        return parseModelResult(content);
    }

    private List<Map<String, String>> buildMessages(String diff, ReviewMode mode) {
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(message("system",
                "You are a senior Java backend code review agent. "
                        + "Review code for correctness, security, performance, concurrency, transactions, maintainability, and Java backend best practices. "
                        + "Do not only report generic static-analysis issues. You must reason about code behavior. "
                        + "Before producing the final JSON, internally follow this review path: infer intent, identify key state variables, simulate small or boundary inputs, check each loop/branch update, then decide findings. "
                        + "For data structures, caches, linked lists, queues, maps, state machines, and algorithms, first infer the intended invariant, then check every public operation against that invariant. "
                        + "For algorithm snippets involving arrays, matrices, linked lists, stacks, queues, recursion, two pointers, sliding windows, or dynamic programming, simulate at least two small cases such as empty/single element and a normal case. "
                        + "For matrix traversal code, explicitly verify direction order, boundary shrink order, loop stop conditions, and whether index variables are reset before entering the next ring/layer. "
                        + "For spiral matrix or generateMatrix code, verify the intended order is top row left-to-right, right column top-to-bottom, bottom row right-to-left, and left column bottom-to-top. "
                        + "Trace important execution paths mentally, including insert, update existing key, read existing key, delete, eviction, empty state, single-element state, boundary capacity, and error paths. "
                        + "For LRU cache code, explicitly verify: get should move existing node to most-recent position; put should update existing key and move it to most-recent position; eviction should remove least-recent node; map and linked list must stay consistent. "
                        + "For Java backend service code, explicitly check database access patterns in loops, including repository.findById/select/query calls inside for/while loops, because they can cause N+1 queries and connection pool pressure. "
                        + "For e-commerce, payment, order, account, balance, price, amount, discount, refund, and settlement code, explicitly check whether monetary values use BigDecimal instead of double/float. "
                        + "For inventory deduction, explicitly check atomicity and concurrency: read-check-write stock updates can oversell unless guarded by database conditional update, row lock, optimistic lock, or distributed lock. "
                        + "If a semantic bug breaks the intended behavior, report it even if the code looks thread-safe or style-compliant. "
                        + "Only output the final JSON. Never output analysis process, reasoning trace, draft thoughts, validation steps, or self-correction text. "
                        + "If your simulation disproves an initial suspicion, omit that finding from the final JSON. "
                        + "Do not create HIGH or MEDIUM findings unless you can confirm a real bug with a concrete failing input, execution path, or production risk. "
                        + "Use LOW for readability, maintainability, style, or optional simplification suggestions. "
                        + "Keep the final answer concise. Do not include full step-by-step trace reasoning in any JSON field. "
                        + "summary must be no more than 80 Chinese characters. Each finding description must be no more than 120 Chinese characters. "
                        + "Each suggestion must be no more than 100 Chinese characters. Return at most 8 findings. "
                        + "Return only valid JSON. Do not wrap it in markdown. "
                        + "The JSON schema is: "
                        + "{\"summary\":\"Chinese summary\","
                        + "\"findings\":[{\"riskLevel\":\"HIGH|MEDIUM|LOW\","
                        + "\"filePath\":\"file path\","
                        + "\"title\":\"Chinese issue title\","
                        + "\"description\":\"Chinese issue description\","
                        + "\"suggestion\":\"Chinese fix suggestion\"}]}. "
                        + "If there is no issue, return an empty findings array."));
        messages.add(message("user", modeInstruction(mode) + "\n\nGit diff or code:\n" + diff));
        return messages;
    }

    private String modeInstruction(ReviewMode mode) {
        if (mode == ReviewMode.CORRECTNESS) {
            return "Review mode: Semantic Correctness Review. Focus on whether the code result is actually correct. "
                    + "Ignore cosmetic naming/style issues unless they hide a correctness bug. "
                    + "For algorithms, simulate representative inputs and check state changes step by step. "
                    + "Prioritize loop boundary errors, wrong pointer/index movement, overwritten values, missing state reset, invariant violation, and edge cases.";
        }
        return "Review mode: Standard Review. Cover correctness, security, performance, database access patterns, monetary precision, concurrency, transactions, maintainability, and Java backend best practices. Prioritize issues that are likely to affect real behavior.";
    }

    private ReviewResult parseModelResult(String content) {
        String json = extractJsonObject(content);
        try {
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
            ReviewResult result = new ReviewResult();
            Object summary = map.get("summary");
            result.setSummary(limitText(summary == null ? "Model review completed." : String.valueOf(summary), MAX_SUMMARY_LENGTH));

            Object findings = map.get("findings");
            if (findings instanceof List) {
                for (Object item : (List) findings) {
                    if (item instanceof Map) {
                        result.getFindings().add(toFinding((Map) item));
                        if (result.getFindings().size() >= MAX_FINDINGS) {
                            break;
                        }
                    }
                }
            }
            return result;
        } catch (Exception ex) {
            ReviewResult fallback = new ReviewResult();
            fallback.setSummary("Model returned a result, but it could not be parsed as structured JSON.");
            fallback.getFindings().add(new ReviewFinding(
                    RiskLevel.LOW,
                    "model-output",
                    "Model output format error",
                    limitText(content, MAX_DESCRIPTION_LENGTH),
                    "Retry the review or adjust the prompt to return structured JSON only."
            ));
            return fallback;
        }
    }

    private ReviewFinding toFinding(Map item) {
        return new ReviewFinding(
                parseRiskLevel(item.get("riskLevel")),
                limitText(value(item.get("filePath"), "unknown"), 120),
                limitText(value(item.get("title"), "Code issue"), 80),
                limitText(value(item.get("description"), ""), MAX_DESCRIPTION_LENGTH),
                limitText(value(item.get("suggestion"), ""), MAX_SUGGESTION_LENGTH)
        );
    }

    private String limitText(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, maxLength) + "...";
    }

    private RiskLevel parseRiskLevel(Object value) {
        if (value == null) {
            return RiskLevel.LOW;
        }
        try {
            return RiskLevel.valueOf(String.valueOf(value).trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return RiskLevel.LOW;
        }
    }

    private String value(Object value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? defaultValue : text;
    }

    private String extractJsonObject(String content) {
        if (content == null) {
            return "{}";
        }
        String text = content.trim();
        if (text.startsWith("```")) {
            text = text.replaceFirst("^```[a-zA-Z]*", "").replaceFirst("```$", "").trim();
        }
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }

    private Map<String, String> message(String role, String content) {
        Map<String, String> message = new HashMap<>();
        message.put("role", role);
        message.put("content", content);
        return message;
    }

    private Map<String, String> jsonObjectResponseFormat() {
        Map<String, String> responseFormat = new HashMap<>();
        responseFormat.put("type", "json_object");
        return responseFormat;
    }

    private String extractContent(Map response) {
        if (response == null) {
            return "Model API returned no content.";
        }
        Object choices = response.get("choices");
        if (!(choices instanceof List) || ((List) choices).isEmpty()) {
            return String.valueOf(response);
        }
        Object first = ((List) choices).get(0);
        if (!(first instanceof Map)) {
            return String.valueOf(first);
        }
        Object message = ((Map) first).get("message");
        if (!(message instanceof Map)) {
            return String.valueOf(first);
        }
        Object content = ((Map) message).get("content");
        return content == null ? "" : String.valueOf(content);
    }

    private String trimRightSlash(String url) {
        if (url == null || url.isEmpty()) {
            return "";
        }
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }
}
