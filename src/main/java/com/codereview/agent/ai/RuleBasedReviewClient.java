package com.codereview.agent.ai;

import com.codereview.agent.model.ReviewFinding;
import com.codereview.agent.model.ReviewMode;
import com.codereview.agent.model.ReviewResult;
import com.codereview.agent.model.RiskLevel;
import org.springframework.util.StringUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RuleBasedReviewClient implements AiReviewClient {

    private static final Pattern FILE_PATTERN = Pattern.compile("^\\+\\+\\+ b/(.+)$", Pattern.MULTILINE);

    @Override
    public ReviewResult reviewDiff(String diff, ReviewMode mode) {
        ReviewResult result = new ReviewResult();
        String filePath = detectFilePath(diff);

        if (!StringUtils.hasText(diff)) {
            result.setSummary("没有检测到有效代码变更。");
            return result;
        }

        checkAlgorithmCorrectness(diff, filePath, mode, result);
        checkJavaBackendRisks(diff, filePath, result);
        checkCommonEngineeringRisks(diff, filePath, result);

        if (result.getFindings().isEmpty()) {
            result.setSummary("本地规则未发现明显风险。建议接入大模型 API 获取更完整的语义级代码审查。审查模式：" + mode);
        } else {
            result.setSummary("本地规则发现 " + result.getFindings().size() + " 个潜在问题。审查模式：" + mode);
        }
        return result;
    }

    private void checkAlgorithmCorrectness(String diff, String filePath, ReviewMode mode, ReviewResult result) {
        if (mode != ReviewMode.CORRECTNESS) {
            return;
        }

        if (containsAny(diff, "generateMatrix", "int[][]", "n / 2")
                && containsAny(diff, "for (; i > x; i--)", "for (;i>x;i--)", "for (; i > top; i--)")
                && containsAny(diff, "for (; j > y; j--)", "for (;j>y;j--)", "for (; j > left; j--)")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.HIGH,
                    filePath,
                    "螺旋矩阵遍历方向可能写反",
                    "generateMatrix 属于典型矩阵分层遍历。每一圈通常应按上边从左到右、右边从上到下、下边从右到左、左边从下到上的顺序填充。当前代码第三段循环在递减 i，第四段循环在递减 j，容易把“走底边”和“走左边”的方向写反，导致覆盖已填充位置或结果顺序错误。",
                    "建议改成 top、bottom、left、right 四边界写法；每填完一条边就收缩对应边界，并用 n=1、n=2、n=3 做最小用例验证输出。"
            ));
        }

        if (containsAny(diff, "generateMatrix", "int[][]")
                && containsAny(diff, "x++", "y++")
                && !containsAny(diff, "i = x", "j = y", "i=x", "j=y", "top++", "left++", "bottom--", "right--")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.MEDIUM,
                    filePath,
                    "下一层遍历起点可能未重置",
                    "代码使用 x/y 表示层数或边界，但每完成一圈后如果没有同步重置 i/j 到下一层起点，下一轮循环可能从上一轮遗留的位置继续执行，造成漏填或覆盖。",
                    "每一层开始时显式设置当前层起点，或者改用 top、bottom、left、right 边界变量来避免 i/j 状态遗留。"
            ));
        }

        if (containsAny(diff, "for (", "while (")
                && containsAny(diff, "i++", "i--", "j++", "j--")
                && containsAny(diff, "int i = 0", "int j = 0")
                && !containsAny(diff, "i = ", "j = ")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.LOW,
                    filePath,
                    "循环索引复用需要重点验证",
                    "多个循环复用 i/j 作为状态变量时，可读性和边界正确性都比较脆弱。如果某个循环结束后的 i/j 值被下一段循环依赖，面试和代码维护时都容易出错。",
                    "建议用语义更明确的变量名，如 row、col、top、bottom、left、right，并用小规模输入手动推演。"
            ));
        }
    }

    private void checkJavaBackendRisks(String diff, String filePath, ReviewResult result) {
        if (containsAny(diff, "double amount", "double balance", "Double amount", "Double balance") && !diff.contains("BigDecimal")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.HIGH,
                    filePath,
                    "金额计算存在精度风险",
                    "代码使用 double 表示余额或转账金额，浮点数在金融金额计算中可能出现精度误差。",
                    "使用 BigDecimal 表示金额，并统一设置舍入规则和精度策略。"
            ));
        }

        if (containsAny(diff, "transfer(", "setBalance(")
                && !containsAny(diff, "amount <= 0", "amount.compareTo", "signum()", "BigDecimal.ZERO")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.MEDIUM,
                    filePath,
                    "缺少金额合法性校验",
                    "转账逻辑只判断余额是否充足，没有校验金额是否大于 0。负数金额可能导致账户余额被反向修改。",
                    "在扣减前校验 amount 必须大于 0，并对非法金额返回明确异常。"
            ));
        }

        if (containsAny(diff, "transfer(", "from.setBalance", "to.setBalance")
                && !containsAny(diff, "synchronized", "@Transactional", "Lock", "ReentrantLock")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.HIGH,
                    filePath,
                    "转账操作缺少原子性保障",
                    "扣减转出账户和增加转入账户是两个独立操作，中间发生异常或并发执行时可能造成余额不一致。",
                    "真实后端场景中应使用数据库事务保证原子性，并结合行锁、乐观锁或分布式锁处理并发转账。"
            ));
        }

        if (containsAny(diff, "for (", "for(", "while (", "while(")
                && containsAny(diff, ".findById(", ".select", ".query", "jdbcTemplate.query", "jdbcTemplate.queryFor")
                && containsAny(diff, "Repository", "repository", "Mapper", "mapper", "JdbcTemplate", "jdbcTemplate")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.MEDIUM,
                    filePath,
                    "循环内查询数据库可能导致 N+1 问题",
                    "在循环中逐条调用 repository/mapper/JdbcTemplate 查询，会随着数据量增加产生大量数据库请求，拉长接口耗时并占用连接池。",
                    "先收集 ID 列表，使用批量查询一次性加载数据，再在内存中按 ID 映射处理。"
            ));
        }

        if (containsAny(diff, "getStock()", "setStock(", "stock")
                && containsAny(diff, "findById", "save(", "productRepository")
                && !containsAny(diff, "where", "stock >=", "@Lock", "PESSIMISTIC_WRITE", "@Version", "synchronized", "ReentrantLock")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.HIGH,
                    filePath,
                    "库存扣减存在并发超卖风险",
                    "代码先查询库存，再在内存中扣减并保存，属于非原子读-改-写操作。高并发下多个请求可能同时读到相同库存并重复扣减。",
                    "使用数据库条件更新，例如 UPDATE product SET stock = stock - ? WHERE id = ? AND stock >= ?，并检查影响行数；或使用行锁/乐观锁。"
            ));
        }
    }

    private void checkCommonEngineeringRisks(String diff, String filePath, ReviewResult result) {
        if (diff.contains("System.out.println")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.LOW,
                    filePath,
                    "调试输出未清理",
                    "代码中出现 System.out.println，生产环境会污染日志且不便于统一检索。",
                    "改为使用日志框架，并按 debug/info/error 区分级别。"
            ));
        }

        if (containsAny(diff, "password", "secret", "token")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.HIGH,
                    filePath,
                    "疑似敏感信息处理风险",
                    "变更内容中出现 password/secret/token 等敏感关键词，可能存在明文存储或泄露风险。",
                    "使用配置中心或环境变量管理密钥，避免将敏感信息写入代码和日志。"
            ));
        }

        if (containsAny(diff, "select *", "SELECT *")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.MEDIUM,
                    filePath,
                    "SQL 字段选择不明确",
                    "使用 select * 会增加无用字段传输，并可能在表结构变化后影响接口稳定性。",
                    "按业务需要显式声明字段，必要时补充索引和分页条件。"
            ));
        }

        if (diff.contains("Thread.sleep")) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.MEDIUM,
                    filePath,
                    "阻塞式等待影响吞吐",
                    "Thread.sleep 会占用业务线程，接口高并发时可能降低吞吐能力。",
                    "优先使用异步任务、延迟队列或事件通知机制。"
            ));
        }

        if (diff.length() > 8000) {
            result.getFindings().add(new ReviewFinding(
                    RiskLevel.LOW,
                    filePath,
                    "单次变更过大",
                    "当前 diff 内容较长，代码审查和回滚成本会增加。",
                    "将需求拆成更小的提交，按功能、重构、测试分别提交。"
            ));
        }
    }

    private String detectFilePath(String diff) {
        Matcher matcher = FILE_PATTERN.matcher(diff == null ? "" : diff);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "unknown";
    }

    private boolean containsAny(String text, String... keywords) {
        if (text == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
