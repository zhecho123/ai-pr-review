const prTab = document.querySelector("#prTab");
const repoTab = document.querySelector("#repoTab");
const snippetTab = document.querySelector("#snippetTab");
const prForm = document.querySelector("#prForm");
const repoForm = document.querySelector("#repoForm");
const snippetForm = document.querySelector("#snippetForm");
const prModeRow = document.querySelector("#prModeRow");
const repoModeRow = document.querySelector("#repoModeRow");
const pullRequestUrlInput = document.querySelector("#pullRequestUrl");
const commentBackInput = document.querySelector("#commentBack");
const repoUrlInput = document.querySelector("#repoUrl");
const baseRefInput = document.querySelector("#baseRef");
const compareRefInput = document.querySelector("#compareRef");
const prModeInput = document.querySelector("#prMode");
const repoModeInput = document.querySelector("#repoMode");
const filePathInput = document.querySelector("#filePath");
const modeInput = document.querySelector("#mode");
const codeInput = document.querySelector("#codeInput");
const submitBtn = document.querySelector("#submitBtn");
const sampleBtn = document.querySelector("#sampleBtn");
const refreshBtn = document.querySelector("#refreshBtn");
const statusText = document.querySelector("#statusText");
const resultBox = document.querySelector("#resultBox");
const taskBadge = document.querySelector("#taskBadge");
const historyList = document.querySelector("#historyList");
const taskCount = document.querySelector("#taskCount");

let reviewType = "pr";
let pollingTimer = null;

const statusLabels = {
    PENDING: "等待中",
    RUNNING: "审查中",
    SUCCESS: "已完成",
    FAILED: "失败"
};

const modeLabels = {
    GENERAL: "标准审查",
    CORRECTNESS: "语义正确性审查"
};

const riskLabels = {
    HIGH: "高危",
    MEDIUM: "中危",
    LOW: "低危"
};

const sampleCode = `public class TransferService {

    public void transfer(Account from, Account to, double amount) {
        if (from.getBalance() < amount) {
            throw new IllegalArgumentException("balance not enough");
        }

        from.setBalance(from.getBalance() - amount);
        to.setBalance(to.getBalance() + amount);
    }
}`;

prTab.addEventListener("click", () => switchMode("pr"));
repoTab.addEventListener("click", () => switchMode("repo"));
snippetTab.addEventListener("click", () => switchMode("snippet"));
submitBtn.addEventListener("click", submitReview);
sampleBtn.addEventListener("click", useSample);
refreshBtn.addEventListener("click", loadHistory);

loadHistory();

function switchMode(type) {
    reviewType = type;
    prTab.classList.toggle("active", type === "pr");
    repoTab.classList.toggle("active", type === "repo");
    snippetTab.classList.toggle("active", type === "snippet");
    prForm.classList.toggle("hidden", type !== "pr");
    prModeRow.classList.toggle("hidden", type !== "pr");
    repoForm.classList.toggle("hidden", type !== "repo");
    repoModeRow.classList.toggle("hidden", type !== "repo");
    snippetForm.classList.toggle("hidden", type !== "snippet");

    if (type === "pr") {
        setStatus("GitHub PR 审查模式。");
    } else if (type === "repo") {
        setStatus("仓库 Diff 审查模式。");
    } else {
        setStatus("代码片段审查模式。");
    }
}

function useSample() {
    if (reviewType === "pr") {
        pullRequestUrlInput.value = "https://github.com/spring-projects/spring-petclinic/pull/1234";
        prModeInput.value = "GENERAL";
        commentBackInput.checked = false;
        return;
    }
    if (reviewType === "repo") {
        repoUrlInput.value = "https://github.com/octocat/Hello-World.git";
        baseRefInput.value = "HEAD~1";
        compareRefInput.value = "HEAD";
        repoModeInput.value = "GENERAL";
        return;
    }
    filePathInput.value = "TransferService.java";
    modeInput.value = "CORRECTNESS";
    codeInput.value = sampleCode;
}

async function submitReview() {
    const request = buildRequest();
    if (!request) {
        return;
    }

    submitBtn.disabled = true;
    setStatus("正在创建审查任务...");
    renderLoading(reviewType === "repo"
        ? "任务已提交，正在生成仓库 Diff 并审查变更代码。"
        : reviewType === "pr"
        ? "任务已提交，正在拉取 PR 变更并进行审查。"
        : "任务已提交，正在审查代码片段。");

    try {
        const response = await fetch(request.url, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(request.payload)
        });
        if (!response.ok) {
            throw new Error(await response.text());
        }
        const data = await response.json();
        taskBadge.textContent = data.taskId;
        setStatus("任务创建成功，等待审查结果...");
        pollTask(data.taskId);
        await loadHistory();
    } catch (error) {
        setStatus("提交失败：" + error.message, true);
        renderError(error.message);
    } finally {
        submitBtn.disabled = false;
    }
}

function buildRequest() {
    if (reviewType === "pr") {
        const payload = {
            pullRequestUrl: pullRequestUrlInput.value.trim(),
            mode: prModeInput.value,
            commentBack: commentBackInput.checked
        };
        if (!payload.pullRequestUrl) {
            setStatus("请先输入 GitHub PR 地址。", true);
            return null;
        }
        return { url: "/api/reviews/pull-request", payload };
    }

    if (reviewType === "repo") {
        const payload = {
            repoUrl: repoUrlInput.value.trim(),
            baseRef: baseRefInput.value.trim() || "main",
            compareRef: compareRefInput.value.trim() || "HEAD",
            mode: repoModeInput.value
        };
        if (!payload.repoUrl) {
            setStatus("请先输入 Git 仓库地址或本地仓库路径。", true);
            return null;
        }
        return { url: "/api/reviews", payload };
    }

    const payload = {
        filePath: filePathInput.value.trim() || "Snippet.java",
        mode: modeInput.value,
        code: codeInput.value
    };
    if (!payload.code.trim()) {
        setStatus("请先输入代码内容。", true);
        return null;
    }
    return { url: "/api/reviews/snippet", payload };
}

function pollTask(taskId) {
    if (pollingTimer) {
        clearInterval(pollingTimer);
    }

    fetchAndRenderTask(taskId);
    pollingTimer = setInterval(async () => {
        const task = await fetchTask(taskId);
        renderTask(task);
        if (task.status === "SUCCESS" || task.status === "FAILED") {
            clearInterval(pollingTimer);
            pollingTimer = null;
            await loadHistory();
        }
    }, 1000);
}

async function fetchAndRenderTask(taskId) {
    const task = await fetchTask(taskId);
    renderTask(task);
}

async function fetchTask(taskId) {
    const response = await fetch(`/api/reviews/${taskId}`);
    if (!response.ok) {
        throw new Error(await response.text());
    }
    return response.json();
}

async function loadHistory() {
    try {
        const response = await fetch("/api/reviews");
        if (!response.ok) {
            throw new Error(await response.text());
        }
        const tasks = await response.json();
        taskCount.textContent = tasks.length;
        historyList.innerHTML = "";

        if (tasks.length === 0) {
            historyList.innerHTML = `<div class="empty-state compact">暂无审查任务。</div>`;
            return;
        }

        tasks.forEach(task => {
            const item = document.createElement("button");
            item.className = "history-item";
            item.type = "button";
            item.innerHTML = `
                <strong>${escapeHtml(shortName(task.repoUrl))}</strong>
                <span>${statusLabel(task.status)} - ${modeLabel(task.mode)}</span>
                <span>${escapeHtml(task.baseRef)} -> ${escapeHtml(task.compareRef)}</span>
                <span>${formatTime(task.createdAt)}</span>
            `;
            item.addEventListener("click", () => {
                taskBadge.textContent = task.id;
                renderTask(task);
            });
            historyList.appendChild(item);
        });
    } catch (error) {
        historyList.innerHTML = `<div class="empty-state compact">历史记录加载失败。</div>`;
    }
}

function renderTask(task) {
    taskBadge.textContent = task.id;

    if (task.status === "PENDING" || task.status === "RUNNING") {
        setStatus(`任务状态：${statusLabel(task.status)}`);
        renderLoading(task.repoUrl && !task.repoUrl.startsWith("snippet://")
            ? task.repoUrl.startsWith("github-pr://")
            ? "正在拉取 PR Diff，并审查本次变更代码。"
            : "正在读取仓库 Diff，并审查本次变更代码。"
            : "正在审查代码片段，请稍等。");
        return;
    }

    if (task.status === "FAILED") {
        setStatus("任务失败。", true);
        renderError(task.errorMessage || "未知错误");
        return;
    }

    setStatus("审查完成。");
    const result = task.result || {};
    const findings = sortFindings(result.findings || []);
    const findingHtml = findings.length === 0
        ? `<div class="empty-state">未发现明显风险。</div>`
        : `<div class="finding-list">${findings.map(renderFinding).join("")}</div>`;

    resultBox.className = "";
    resultBox.innerHTML = `
        ${renderMeta(task)}
        ${renderStats(findings)}
        <div class="summary">${escapeHtml(result.summary || "审查完成。")}</div>
        ${findingHtml}
    `;
}

function renderMeta(task) {
    const commentStatus = task.commentBackRequested
        ? `${escapeHtml(commentStatusLabel(task.commentBackStatus))}${task.githubCommentUrl ? `<br><a href="${escapeHtml(task.githubCommentUrl)}" target="_blank" rel="noreferrer">查看评论</a>` : ""}`
        : "未启用";
    return `
        <div class="meta-grid">
            <span><strong>审查目标</strong>${escapeHtml(task.repoUrl || "-")}</span>
            <span><strong>版本范围</strong>${escapeHtml(task.baseRef || "-")} -> ${escapeHtml(task.compareRef || "-")}</span>
            <span><strong>任务状态</strong>${statusLabel(task.status)}</span>
            <span><strong>PR 回写</strong>${commentStatus}</span>
        </div>
    `;
}

function renderStats(findings) {
    const stats = findings.reduce((acc, finding) => {
        acc[finding.riskLevel] = (acc[finding.riskLevel] || 0) + 1;
        return acc;
    }, { HIGH: 0, MEDIUM: 0, LOW: 0 });

    return `
        <div class="stats">
            <span><strong>${findings.length}</strong> 个问题</span>
            <span class="stat-high">高危 ${stats.HIGH || 0}</span>
            <span class="stat-medium">中危 ${stats.MEDIUM || 0}</span>
            <span class="stat-low">低危 ${stats.LOW || 0}</span>
        </div>
    `;
}

function sortFindings(findings) {
    const weight = { HIGH: 0, MEDIUM: 1, LOW: 2 };
    return [...findings].sort((a, b) => {
        return (weight[a.riskLevel] || 3) - (weight[b.riskLevel] || 3);
    });
}

function renderFinding(finding) {
    return `
        <article class="finding">
            <div class="finding-header">
                <span class="risk ${escapeHtml(finding.riskLevel)}">${escapeHtml(riskLabel(finding.riskLevel))}</span>
                <span class="finding-title">${escapeHtml(finding.title)}</span>
            </div>
            <div class="file-path">${escapeHtml(finding.filePath || "未知文件")}</div>
            <p>${escapeHtml(finding.description || "")}</p>
            <p><strong>修改建议：</strong>${escapeHtml(finding.suggestion || "")}</p>
        </article>
    `;
}

function renderLoading(message) {
    resultBox.className = "empty-state";
    resultBox.textContent = message;
}

function renderError(message) {
    resultBox.className = "empty-state";
    resultBox.textContent = message;
}

function setStatus(message, isError = false) {
    statusText.textContent = message;
    statusText.style.color = isError ? "#dc2626" : "#667085";
}

function shortName(value) {
    if (!value) {
        return "-";
    }
    if (value.startsWith("snippet://")) {
        return value.replace("snippet://", "代码片段：");
    }
    if (value.startsWith("github-pr://")) {
        return value.replace("github-pr://", "PR：");
    }
    const parts = value.split(/[\\/]/);
    return parts.slice(-2).join("/").replace(".git", "");
}

function statusLabel(value) {
    return statusLabels[value] || value || "-";
}

function modeLabel(value) {
    return modeLabels[value] || value || "-";
}

function riskLabel(value) {
    return riskLabels[value] || value || "-";
}

function commentStatusLabel(value) {
    if (!value) {
        return "-";
    }
    if (value.startsWith("FAILED:")) {
        return "失败：" + value.slice("FAILED:".length).trim();
    }
    return statusLabel(value);
}

function formatTime(value) {
    if (!value) {
        return "-";
    }
    return value.replace("T", " ").slice(0, 19);
}

function escapeHtml(value) {
    return String(value || "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}
