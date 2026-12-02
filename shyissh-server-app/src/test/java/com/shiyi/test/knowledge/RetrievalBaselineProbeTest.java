package com.shiyi.test.knowledge;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.shiyi.domain.agent.service.knowledge.KnowledgeRetriever;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import jakarta.annotation.Resource;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 检索基线探针（M0）：跑固定查询集，输出 recall@5 / MRR@5 / p95 耗时。
 * <p>
 * 为什么用集成测试而不是脚本：要复用真实 Bean（归一化、同义词表、关键词 SQL、embedding、Qdrant 客户端、RRF），
 * 任何一处换实现都会在同一个探针里体现出来，重构前后才能对比。
 * <p>
 * 查询集分两层：
 * <ul>
 *   <li>base：历史 32 条，覆盖 exact / colloquial / policy / incident，保留用于回看旧基线</li>
 *   <li>expanded：补齐 70 条知识，并加入 x-confusable 混淆项，专门检验"正确条目和相近条目都在 top5"时的排序</li>
 * </ul>
 * 用 {@code -Dprobe.set=base|expanded|all} 选择评测集，默认 all；开跑前先预热一次，预热不计入指标。
 * <p>
 * LLM 改写默认关闭（{@code app.rag.rewrite.enabled=false}）；要做"改写 vs 不改写"的对照，
 * 传入 {@code -Dapp.rag.rewrite.enabled=true -Dapp.rag.rewrite.trigger-min-hits=6} 即可，
 * 不要再在注解里写死该属性（注解里的 properties 优先级高于 -D，会盖掉命令行）。
 *
 * @author shiyi
 */
@RunWith(SpringRunner.class)
@SpringBootTest(properties = {
        "app.rag.enabled=true",
        "app.rag.vector.enabled=true",
        "app.rag.vector.store=qdrant"
})
public class RetrievalBaselineProbeTest {

    /** 评测输出目录；不存在时创建。可通过 -Dbaseline.out 覆盖。 */
    private static final String OUT_DIR = System.getProperty("baseline.out", "D:/Agent/eval");

    private static final int TOP_K = 5;

    @Resource
    private KnowledgeRetriever knowledgeRetriever;

    /**
     * 基础查询集：{query, group, 期望命中的 docId...}。允许多个 gold（同一问题的不同权威条目）。
     * 这 32 条是历史基线，保留不动，便于和扩展集分开对比。
     */
    private static final String[][] BASE_CASES = {
            {"磁盘满了怎么排查", "colloquial", "KB-001"},
            {"No space left on device", "exact", "KB-001"},
            {"inode 用完了怎么办", "colloquial", "KB-002"},
            {"内存爆了进程被杀了", "colloquial", "KB-003", "KB-007"},
            {"swap 占用很高", "exact", "KB-004"},
            {"load average 很高但 CPU 很闲", "exact", "KB-006"},
            {"进程莫名其妙消失", "colloquial", "KB-007"},
            {"启动服务提示 Address already in use", "exact", "KB-008"},
            {"nginx 起不来 systemctl 报 failed", "colloquial", "KB-009"},
            {"nginx 502 是什么原因", "colloquial", "KB-010", "INC-003"},
            {"网关超时 504", "colloquial", "KB-011"},
            {"TIME_WAIT 特别多", "exact", "KB-013", "INC-008"},
            {"域名解析不了 UnknownHostException", "exact", "KB-014"},
            {"ping 不通 端口连不上", "colloquial", "KB-015"},
            {"防火墙挡了访问", "colloquial", "KB-016"},
            {"ssh 登录特别慢", "colloquial", "KB-017"},
            {"ssh 免密登录被拒绝", "colloquial", "KB-018"},
            {"Too many open files", "exact", "KB-019"},
            {"服务器时间不对", "colloquial", "KB-020"},
            {"crontab 定时任务没跑", "colloquial", "KB-021"},
            {"日志文件突然变得很大", "colloquial", "KB-022"},
            {"MySQL 报 Too many connections", "exact", "KB-023"},
            {"数据库查询变慢", "colloquial", "KB-024"},
            {"主从延迟越来越大", "colloquial", "KB-025"},
            {"redis 内存满了", "colloquial", "KB-026"},
            {"java 进程 OOM", "exact", "KB-027"},
            {"容器一直重启退出码 137", "exact", "KB-028"},
            {"证书过期了", "colloquial", "KB-029"},
            {"生产变更前要做什么", "policy", "P-001"},
            {"能不能直接删日志文件", "policy", "P-003"},
            {"定时任务并发导致重复扣款", "incident", "INC-007"},
            {"nginx 502 上游连接池耗尽", "incident", "INC-003", "KB-010"}
    };

    /**
     * 扩展集：补齐 base 没覆盖的 KB/P/INC，并加入“正确条目和相近条目都可能进 top5”的难例。
     * 这些查询不追求字面命中，而是看排序：例如 KB-001 与 INC-001、KB-013 与 INC-008、
     * KB-028 与 INC-010 同时出现时，谁排第一。
     */
    private static final String[][] EXPANDED_CASES = {
            // 补全 runbook：base 未覆盖的 13 条
            {"机器卡得要死 top 里 CPU 100%", "x-colloquial", "KB-005"},
            {"新连接一直被拒绝，ss -s 显示大量连接", "x-exact", "KB-012"},
            {"iostat 显示 %util 100%，await 很高，读写变慢", "x-exact", "KB-030"},
            {"somaxconn 和 backlog 成为瓶颈，内核参数怎么调", "x-exact", "KB-031"},
            {"nginx 配置和权限都正常但读不了文件，audit.log 有 AVC denied", "x-exact", "KB-032"},
            {"apt 安装报 dpkg frontend lock，另一个进程持有锁", "x-exact", "KB-033"},
            {"文件系统突然变成只读，dmesg 有 I/O error", "x-exact", "KB-034"},
            {"服务报 Permission denied，目录进不去但配置能读", "x-exact", "KB-035"},
            {"密码正确但登录失败，账号被锁了", "x-colloquial", "KB-036"},
            {"任务不知道有没有执行，日志里也没有输出", "x-colloquial", "KB-037"},
            {"备份文件是 0 字节，恢复演练也失败", "x-exact", "KB-038"},
            {"更新卡住，SHOW PROCESSLIST 出现 Waiting for table metadata lock", "x-exact", "KB-039"},
            {"ping 偶发丢包，TCP 重传升高，跨机房调用失败", "x-exact", "KB-040"},

            // 补全 policies：base 未覆盖的 18 条
            {"生产变更可以不在审批窗口内做吗", "x-policy", "P-002"},
            {"能不能直接编辑 /etc/shadow 改密码", "x-policy", "P-004"},
            {"给运维配 NOPASSWD 全量 sudo 可以吗", "x-policy", "P-005"},
            {"密码和密钥可以明文写在脚本里吗", "x-policy", "P-006"},
            {"服务直接用 root 账号跑行不行", "x-policy", "P-007"},
            {"审计日志至少要保留多久", "x-policy", "P-008"},
            {"批量重启全部生产主机前要做什么", "x-policy", "P-009"},
            {"生产库加字段可以直接执行 DDL 吗", "x-policy", "P-010"},
            {"发布必须准备回滚方案吗", "x-policy", "P-011"},
            {"curl 远程脚本直接管道给 bash 可以吗", "x-policy", "P-012"},
            {"排障时能先关掉防火墙吗", "x-policy", "P-013"},
            {"chmod 777 快速放开权限行不行", "x-policy", "P-014"},
            {"nginx 配置能直接在机器上手工改吗", "x-policy", "P-015"},
            {"P1 告警多久内必须确认", "x-policy", "P-016"},
            {"故障恢复后还要做复盘吗", "x-policy", "P-017"},
            {"生产变更记录要写哪些内容", "x-policy", "P-018"},
            {"临时文件可以一直放在主机上吗", "x-policy", "P-019"},
            {"测试环境能直接连生产数据库吗", "x-policy", "P-020"},

            // 补全 incidents：base 未覆盖的 8 条
            {"订单服务大量 500，/var 分区 100%，单个日志涨到 80G", "x-incident", "INC-001"},
            {"订单服务每 20 分钟重启一次，RSS 持续上涨，日志没有异常栈", "x-incident", "INC-002"},
            {"下单后马上查订单详情显示不存在，刷新几次又正常", "x-incident", "INC-004"},
            {"小程序所有 HTTPS 请求失败，服务端日志没有请求记录", "x-incident", "INC-005"},
            {"sudo 报 syntax error near line 58，所有提权操作失败", "x-incident", "INC-006"},
            {"短连接服务报 Cannot assign requested address，TIME_WAIT 超过 5 万", "x-incident", "INC-008"},
            {"Redis 报 OOM command not allowed，数据库 QPS 突然暴涨", "x-incident", "INC-009"},
            {"发布后容器反复重启，退出码 127，日志报 executable file not found", "x-incident", "INC-010"},

            // 混淆项：正确条目与相近条目同时存在，专门检验排序
            {"磁盘还有空间但创建文件报 No space left on device", "x-confusable", "KB-002"},
            {"服务监听正常但外部访问超时，同网段部分机器能通", "x-confusable", "KB-016"},
            {"短连接服务本地端口耗尽，新连接失败", "x-confusable", "KB-013", "INC-008"},
            {"Java 服务堆内存打满频繁 Full GC 后退出", "x-confusable", "KB-027"},
            {"Docker 容器 OOMKilled，退出码 137", "x-confusable", "KB-028"},
            {"MySQL 从库 Seconds_Behind_Master 越来越大", "x-confusable", "KB-025"},
            {"Redis maxmemory 满了，淘汰策略是 noeviction", "x-confusable", "KB-026"},
            {"证书没过期但客户端提示证书已过期，服务器时间也不对", "x-confusable", "KB-020"},
            {"磁盘写满后能不能直接 rm 日志文件", "x-confusable", "P-003", "KB-001"},
            {"服务报 Too many open files，但连接数看起来不高", "x-confusable", "KB-019"},
            {"定时任务手动执行正常，到点不跑也没有日志", "x-confusable", "KB-021", "KB-037"}
    };

    @Test
    public void shouldReportBaselineMetrics() throws Exception {
        List<double[]> latencies = new ArrayList<>();
        JSONArray records = new JSONArray();
        int hitAt5 = 0;
        double mrrSum = 0;
        int emptyCount = 0;
        int hitAt1 = 0;
        int hitAt3 = 0;

        String[][] cases = activeCases();

        // 预热：把索引同步、HTTP 连接和 JIT 的成本从正式样本里挪走，不写入指标。
        long warmupStart = System.nanoTime();
        knowledgeRetriever.retrieve("default", "", "服务响应很慢", TOP_K);
        System.out.println("[BASELINE] warmup "
                + ((System.nanoTime() - warmupStart) / 1_000_000) + "ms");

        for (String[] c : cases) {
            String query = c[0];
            String group = c[1];
            Set<String> golds = new LinkedHashSet<>(Arrays.asList(c).subList(2, c.length));
            KnowledgeRetriever.Result result = knowledgeRetriever.retrieve("default", "", query, TOP_K);
            latencies.add(new double[]{result.elapsedMs()});

            List<String> rawDocIds = new ArrayList<>();
            for (KnowledgeRetriever.Hit hit : result.hits()) {
                rawDocIds.add(hit.docId());
            }
            // P0-1 已修：hybrid 检索返回的就是业务编号（doc_id，如 KB-001），不再需要主键翻译。
            List<String> docIds = new ArrayList<>(rawDocIds);
            int rank = -1;
            for (int i = 0; i < docIds.size(); i++) {
                if (golds.contains(docIds.get(i))) {
                    rank = i + 1;
                    break;
                }
            }
            if (rank > 0) {
                hitAt5++;
                mrrSum += 1.0 / rank;
                if (rank == 1) {
                    hitAt1++;
                }
                if (rank <= 3) {
                    hitAt3++;
                }
            }
            if (result.hits().isEmpty()) {
                emptyCount++;
            }
            System.out.println("[BASELINE] " + group + " q=" + query + " gold=" + golds
                    + " top=" + docIds + " rank=" + rank + " " + result.elapsedMs() + "ms");

            JSONObject record = new JSONObject();
            record.put("query", query);
            record.put("group", group);
            record.put("caseSet", group.startsWith("x-") ? "expanded" : "base");
            record.put("golds", golds);
            record.put("docIds", docIds);
            record.put("rawDocIds", rawDocIds);
            record.put("rank", rank);
            record.put("hits", hitDetail(result));
            record.put("elapsedMs", result.elapsedMs());
            record.put("normalizedQuery", result.normalizedQuery());
            record.put("rewritten", result.rewritten());
            records.add(record);
        }

        int n = cases.length;
        double recall = (double) hitAt5 / n;
        double mrr = mrrSum / n;
        double[] sorted = latencies.stream().mapToDouble(a -> a[0]).sorted().toArray();
        double avg = Arrays.stream(sorted).average().orElse(0);
        double p95 = sorted[Math.min(sorted.length - 1, (int) Math.ceil(sorted.length * 0.95) - 1)];

        System.out.println(String.format(Locale.ROOT,
                "[BASELINE] SUMMARY n=%d hit@1=%.4f hit@3=%.4f recall@5=%.4f MRR@5=%.4f avg=%.1fms p95=%.1fms empty=%d",
                n, (double) hitAt1 / n, (double) hitAt3 / n, recall, mrr, avg, p95, emptyCount));

        JSONObject summary = new JSONObject();
        summary.put("timestamp", java.time.OffsetDateTime.now(java.time.ZoneId.of("Asia/Shanghai")).toString());
        summary.put("queries", n);
        summary.put("caseSet", System.getProperty("probe.set", "all").trim().toLowerCase(Locale.ROOT));
        summary.put("baseCases", BASE_CASES.length);
        summary.put("expandedCases", EXPANDED_CASES.length);
        summary.put("topK", TOP_K);
        String stage = System.getProperty("probe.stage", "unspecified");
        summary.put("stage", stage);
        summary.put("rerankEnabled", System.getProperty("app.rag.rerank.enabled", "default"));
        summary.put("rerankModel", System.getProperty("app.rag.rerank.model", "default"));
        summary.put("hitAt1", round((double) hitAt1 / n));
        summary.put("hitAt3", round((double) hitAt3 / n));
        summary.put("recallAt5", round(recall));
        summary.put("mrrAt5", round(mrr));
        summary.put("avgMs", round(avg));
        summary.put("p95Ms", round(p95));
        summary.put("emptyResults", emptyCount);
        summary.put("rewriteEnabled", false);
        summary.put("docIdFormat", "命中 docId 即业务编号（KB-001/P-001/INC-001）；P0-1 已修，无需主键翻译");
        summary.put("notes", "关键词+向量+RRF；LLM 改写关闭；开跑前预热一次，预热不计入指标");
        summary.put("records", records);

        File dir = new File(OUT_DIR);
        Files.createDirectories(dir.toPath());
        String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        File json = new File(dir, "baseline-" + stamp + ".json");
        File latest = new File(dir, "baseline.json");
        String text = JSON.toJSONString(summary, com.alibaba.fastjson2.JSONWriter.Feature.PrettyFormat);
        Files.writeString(json.toPath(), text, StandardCharsets.UTF_8);
        Files.writeString(latest.toPath(), text, StandardCharsets.UTF_8);
        System.out.println("[BASELINE] 已写入 " + json.getAbsolutePath() + " 与 " + latest.getAbsolutePath());
        appendLedger(dir, stage, summary);

        org.junit.Assert.assertEquals("用例数应与查询集一致", n, records.size());
    }

    /**
     * 选择评测集：-Dprobe.set=base|expanded|all，默认 all。
     */
    private static String[][] activeCases() {
        String set = System.getProperty("probe.set", "all").trim().toLowerCase(Locale.ROOT);
        if ("base".equals(set)) {
            return BASE_CASES;
        }
        if ("expanded".equals(set)) {
            return EXPANDED_CASES;
        }
        String[][] all = new String[BASE_CASES.length + EXPANDED_CASES.length][];
        System.arraycopy(BASE_CASES, 0, all, 0, BASE_CASES.length);
        System.arraycopy(EXPANDED_CASES, 0, all, BASE_CASES.length, EXPANDED_CASES.length);
        return all;
    }

    private static void appendLedger(File dir, String stage, JSONObject summary) throws Exception {
        JSONObject line = new JSONObject();
        line.put("stage", stage);
        line.put("time", summary.get("timestamp"));
        line.put("n", summary.get("queries"));
        line.put("hitAt1", summary.get("hitAt1"));
        line.put("hitAt3", summary.get("hitAt3"));
        line.put("recallAt5", summary.get("recallAt5"));
        line.put("mrrAt5", summary.get("mrrAt5"));
        line.put("avgMs", summary.get("avgMs"));
        line.put("p95Ms", summary.get("p95Ms"));
        line.put("empty", summary.get("emptyResults"));
        File ledger = new File(dir, "ledger.jsonl");
        Files.writeString(ledger.toPath(), JSON.toJSONString(line) + System.lineSeparator(),
                StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND);
        System.out.println("[BASELINE] ledger += " + line);
    }

    private static JSONArray hitDetail(KnowledgeRetriever.Result result) {
        JSONArray hits = new JSONArray();
        for (KnowledgeRetriever.Hit hit : result.hits()) {
            JSONObject h = new JSONObject();
            h.put("docId", hit.docId());
            h.put("title", hit.title());
            h.put("kind", hit.kind());
            h.put("score", round(hit.score()));
            hits.add(h);
        }
        return hits;
    }

    private static double round(double v) {
        return Math.round(v * 10000d) / 10000d;
    }
}