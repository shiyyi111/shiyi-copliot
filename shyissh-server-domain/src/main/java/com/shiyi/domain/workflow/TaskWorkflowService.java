package com.shiyi.domain.workflow;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.shiyi.domain.agent.graph.GraphStateKeys;
import com.shiyi.domain.agent.service.chat.GraphChatService;
import com.shiyi.domain.agent.service.tool.guard.CommandGuard;
import com.shiyi.domain.approval.model.entity.ApprovalRequest;
import com.shiyi.domain.approval.model.valobj.ApprovalDecision;
import com.shiyi.domain.approval.model.valobj.ApprovalStatus;
import com.shiyi.domain.approval.service.ApprovalService;
import com.shiyi.domain.change.adapter.ChangeRepository;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.change.model.valobj.ChangeStatus;
import com.shiyi.domain.change.model.valobj.RiskLevel;
import com.shiyi.domain.change.service.ChangePlanHasher;
import com.shiyi.domain.change.service.ChangePlanValidator;
import com.shiyi.domain.change.service.RiskAssessor;
import com.shiyi.domain.event.model.valobj.TaskEventType;
import com.shiyi.domain.event.service.TaskEventService;
import com.shiyi.domain.evidence.adapter.EvidenceRepository;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.execute.model.entity.ExecutionContext;
import com.shiyi.domain.execute.service.CommandExecutor;
import com.shiyi.domain.knowledge.service.KnowledgeService;
import com.shiyi.domain.lock.service.SessionLock;
import com.shiyi.domain.observability.service.TaskMetrics;
import com.shiyi.domain.report.adapter.TaskReportRepository;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.report.service.ReportGenerator;
import com.shiyi.domain.rollback.model.entity.RollbackResult;
import com.shiyi.domain.rollback.model.valobj.RollbackStatus;
import com.shiyi.domain.rollback.service.impl.DefaultRollbackExecutor;
import com.shiyi.domain.task.model.entity.Task;
import com.shiyi.domain.task.model.entity.TaskContract;
import com.shiyi.domain.task.model.valobj.TaskStatus;
import com.shiyi.domain.task.service.TaskService;
import com.shiyi.domain.template.model.entity.ChangeTemplate;
import com.shiyi.domain.template.service.ChangeTemplateService;
import com.shiyi.domain.verify.model.entity.CheckResult;
import com.shiyi.domain.verify.model.entity.VerificationCheck;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.entity.VerificationResult;
import com.shiyi.domain.verify.model.valobj.CheckType;
import com.shiyi.domain.verify.model.valobj.OnFail;
import com.shiyi.domain.verify.model.valobj.VerificationStatus;
import com.shiyi.domain.verify.service.impl.CommandCheckRunner;
import com.shiyi.domain.verify.service.impl.DefaultVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * v1.2 任务工作流：把 Task / Change / Approval / Execute / Verify / Rollback / Report / Event 串成一条链。
 *
 * <pre>
 * 创建 Task
 *   → 诊断（九节点只读）
 *   → 生成 ChangeRequest（不需要变更则直接报告）
 *   → 校验 / 风险 / planHash
 *   → 创建审批单
 *   → 人工批准
 *   → 执行（整单批准，步骤免逐条 CONFIRM，BLOCK 仍拦）
 *   → 三态验证
 *   → 失败回滚
 *   → 报告 + 知识草稿
 * </pre>
 *
 * <p>九节点图不承担变更生命周期；这里只调用它做诊断。审批可能跨小时，
 * 执行入口由 ApprovalController 回调，不能把整条流程塞在一个 HTTP 请求里。</p>
 */
@Service
public class TaskWorkflowService {

    private static final Logger log = LoggerFactory.getLogger(TaskWorkflowService.class);

    private final TaskService taskService;

    private final TaskEventService eventService;

    private final ChangeRepository changeRepository;

    private final ApprovalService approvalService;

    private final ReportGenerator reportGenerator;

    private final ChangePlanner changePlanner;

    private final ChangeTemplateService templateService;

    private final ObjectProvider<GraphChatService> graphChatProvider;

    private final ObjectProvider<CommandExecutor> executorProvider;

    private final ObjectProvider<TaskReportRepository> reportRepositoryProvider;

    private final ObjectProvider<EvidenceRepository> evidenceRepositoryProvider;

    private final ObjectProvider<KnowledgeService> knowledgeServiceProvider;

    private final ObjectProvider<SessionLock> sessionLockProvider;

    private final ObjectProvider<TaskMetrics> taskMetricsProvider;

    private final ObjectProvider<ThreadPoolExecutor> threadPoolProvider;

    private final ChangePlanValidator planValidator = new ChangePlanValidator();

    private final RiskAssessor riskAssessor = new RiskAssessor();

    @Value("${app.change.approval-ttl-seconds:600}")
    private long approvalTtlSeconds = 600;

    @Value("${app.change.step-timeout-seconds:60}")
    private long stepTimeoutSeconds = 60;

    public TaskWorkflowService(TaskService taskService,
                               TaskEventService eventService,
                               ChangeRepository changeRepository,
                               ApprovalService approvalService,
                               ReportGenerator reportGenerator,
                               ChangePlanner changePlanner,
                               ChangeTemplateService templateService,
                               ObjectProvider<GraphChatService> graphChatProvider,
                               ObjectProvider<CommandExecutor> executorProvider,
                               ObjectProvider<TaskReportRepository> reportRepositoryProvider,
                               ObjectProvider<EvidenceRepository> evidenceRepositoryProvider,
                               ObjectProvider<KnowledgeService> knowledgeServiceProvider,
                               ObjectProvider<SessionLock> sessionLockProvider,
                               ObjectProvider<TaskMetrics> taskMetricsProvider,
                               ObjectProvider<ThreadPoolExecutor> threadPoolProvider) {
        this.taskService = taskService;
        this.eventService = eventService;
        this.changeRepository = changeRepository;
        this.approvalService = approvalService;
        this.reportGenerator = reportGenerator;
        this.changePlanner = changePlanner;
        this.templateService = templateService;
        this.graphChatProvider = graphChatProvider;
        this.executorProvider = executorProvider;
        this.reportRepositoryProvider = reportRepositoryProvider;
        this.evidenceRepositoryProvider = evidenceRepositoryProvider;
        this.knowledgeServiceProvider = knowledgeServiceProvider;
        this.sessionLockProvider = sessionLockProvider;
        this.taskMetricsProvider = taskMetricsProvider;
        this.threadPoolProvider = threadPoolProvider;
    }

    // ------------------------------------------------------------------
    // 入口
    // ------------------------------------------------------------------

    /** 异步启动诊断阶段；POST /api/tasks 创建任务后调用。 */
    public void start(String taskId) {
        submit(() -> diagnosisPhase(taskId, null));
    }

    /**
     * 继续一次诊断：只允许“诊断不完整”的任务，且最多续查一次。
     * 续查仍然只读，不会执行变更；补不齐就停在诊断不完整，由用户决定是否取消。
     */
    public void continueDiagnosis(String taskId) {
        Task task = taskService.get(taskId);
        if (task.getStatus() != TaskStatus.DIAGNOSIS_INCOMPLETE) {
            throw new IllegalStateException("TASK_NOT_DIAGNOSIS_INCOMPLETE: " + task.getStatus());
        }
        TaskContract contract = task.getContract();
        int attempt = contract == null ? 0 : contract.getDiagnosisAttempt();
        if (attempt >= 1) {
            throw new IllegalStateException("DIAGNOSIS_CONTINUATION_EXHAUSTED");
        }
        TaskContract next = contract == null ? TaskContract.builder().build() : contract;
        next.setDiagnosisAttempt(attempt + 1);
        taskService.updateContract(taskId, next);
        taskService.transition(taskId, TaskStatus.DIAGNOSING);
        String prompt = continuationPrompt(task);
        submit(() -> diagnosisPhase(taskId, prompt));
    }

    /** 审批通过/编辑后异步执行变更；ApprovalController 决策后调用。 */
    public void onApprovalDecided(String approvalId) {
        ApprovalRequest approval = approvalService.get(approvalId);
        if (approval.getStatus() != ApprovalStatus.APPROVED
                && approval.getStatus() != ApprovalStatus.EDITED) {
            onApprovalClosed(approvalId);
            return;
        }
        submit(() -> executionPhase(approvalId));
    }

    /** 审批拒绝/取消/过期：任务收口并生成报告。 */
    public void onApprovalClosed(String approvalId) {
        ApprovalRequest approval = approvalService.get(approvalId);
        Task task = taskService.get(approval.getTaskId());
        TaskEventType type = switch (approval.getStatus()) {
            case REJECTED -> TaskEventType.REJECTED;
            case CANCELLED -> TaskEventType.CANCELLED;
            case EXPIRED -> TaskEventType.EXPIRED;
            default -> TaskEventType.MILESTONE;
        };
        event(task.getId(), type, payload("approvalId", approval.getId(),
                "status", approval.getStatus() == null ? "" : approval.getStatus().name()));
        ChangeRequest change = changeRepository.findById(approval.getChangeId());
        if (change != null) {
            change.setStatus(switch (approval.getStatus()) {
                case REJECTED -> ChangeStatus.REJECTED;
                case CANCELLED -> ChangeStatus.CANCELLED;
                case EXPIRED -> ChangeStatus.EXPIRED;
                default -> change.getStatus();
            });
            change.setUpdatedAt(new Date());
            changeRepository.save(change);
        }
        TaskStatus target = approval.getStatus() == ApprovalStatus.CANCELLED
                ? TaskStatus.CANCELLED : TaskStatus.FAILED;
        finish(task, change, approval, null, null, target);
    }

    /**
     * 人工编辑计划并重新计算 planHash。
     * <p>EDIT 不是“改个 hash 就执行”：必须重新校验步骤/回滚/验证，再更新变更单。</p>
     */
    public ApprovalRequest editPlan(String approvalId, String editedPlanJson, String userId) {
        ApprovalRequest approval = approvalService.get(approvalId);
        if (approval.getStatus() != ApprovalStatus.PENDING) {
            throw new IllegalStateException("APPROVAL_NOT_PENDING: " + approval.getStatus());
        }
        if (editedPlanJson == null || editedPlanJson.isBlank()) {
            throw new IllegalArgumentException("EDITED plan is blank");
        }
        ChangeRequest change = changeRepository.findById(approval.getChangeId());
        if (change == null) {
            throw new IllegalArgumentException("CHANGE_NOT_FOUND: " + approval.getChangeId());
        }
        ChangeRequest edited = JSON.parseObject(editedPlanJson, ChangeRequest.class);
        if (edited == null) {
            throw new IllegalArgumentException("EDITED plan is not valid JSON");
        }
        edited.setId(change.getId());
        edited.setTaskId(change.getTaskId());
        edited.setStatus(ChangeStatus.RISK_ASSESSED);
        planValidator.validateForApproval(edited);
        rejectBlockedCommands(edited);
        edited.setRisk(riskAssessor.assess(edited));
        edited.setPlanHash(ChangePlanHasher.hash(edited));
        changeRepository.save(edited);
        return approvalService.decide(approvalId, userId, ApprovalDecision.EDIT, edited.getPlanHash());
    }

    /** 手工回滚：只允许失败态任务，且只回滚已执行步骤。 */
    public RollbackResult manualRollback(String changeId, String userId) {
        ChangeRequest change = changeRepository.findById(changeId);
        if (change == null) {
            throw new IllegalArgumentException("CHANGE_NOT_FOUND: " + changeId);
        }
        Task task = taskService.get(change.getTaskId());
        if (task.getStatus() != TaskStatus.FAILED) {
            throw new IllegalStateException("only FAILED task can be manually rolled back, current=" + task.getStatus());
        }
        CommandExecutor executor = executor();
        ExecutionContext ctx = context(task, change);
        Set<Integer> executed = changeRepository.listExecutedSeqs(changeId);
        RollbackResult result = new DefaultRollbackExecutor(executor).rollback(change, executed, ctx);
        event(task.getId(), result.getStatus() == RollbackStatus.ROLLED_BACK
                ? TaskEventType.ROLLED_BACK : TaskEventType.ROLLBACK_FAILED,
                payload("changeId", changeId, "failures", result.getFailures()));
        Task refreshed = taskService.get(task.getId());
        TaskStatus target = result.getStatus() == RollbackStatus.ROLLED_BACK
                ? TaskStatus.ROLLED_BACK : TaskStatus.FAILED;
        finish(refreshed, change, approvalOf(change), null, result, target);
        return result;
    }

    // ------------------------------------------------------------------
    // 诊断阶段
    // ------------------------------------------------------------------

    private void diagnosisPhase(String taskId, String continuationPrompt) {
        Task task = taskService.get(taskId);
        SessionLock lock = sessionLockProvider == null ? null : sessionLockProvider.getIfAvailable();
        String owner = "task:" + taskId + ":" + UUID.randomUUID();
        boolean locked = lock == null || lock.tryLock(task.getSessionId(), owner, Duration.ofMinutes(30));
        if (!locked) {
            fail(taskId, "TASK_BUSY: 会话正在执行另一个任务");
            return;
        }
        try {
            metrics(m -> m.taskCreated());
            if (task.getStatus() == TaskStatus.CREATED) {
                transition(taskId, TaskStatus.DIAGNOSING, TaskEventType.DIAGNOSING, Map.of());
            }
            TaskContract contract = contract(task);
            taskService.updateContract(taskId, contract);

            DiagnosisOutcome outcome = diagnose(task, continuationPrompt);
            String diagnosis = outcome.answer();
            taskService.saveResult(taskId, diagnosis, null, null);

            if (!outcome.completed()) {
                transition(taskId, TaskStatus.DIAGNOSIS_INCOMPLETE,
                        TaskEventType.DIAGNOSIS_INCOMPLETE, payload(
                                "stopReason", outcome.stopReason(),
                                "diagnosis", diagnosis,
                                "attempt", contract.getDiagnosisAttempt()));
                finishIncomplete(taskService.get(taskId));
                return;
            }

            transition(taskId, TaskStatus.DIAGNOSED, TaskEventType.DIAGNOSED,
                    payload("diagnosis", diagnosis));

            Task diagnosed = taskService.get(taskId);
            ChangeRequest change = changePlanner.plan(diagnosed);
            if (change == null) {
                // 没有明确修复动作：只出诊断报告，不伪造变更单
                finish(diagnosed, null, null, null, null, TaskStatus.COMPLETED);
                return;
            }
            submitChange(taskId, change);
        } catch (Exception e) {
            log.error("[workflow] 诊断阶段失败 task={}", taskId, e);
            fail(taskId, "WORKFLOW_ERROR: " + e.getMessage());
        } finally {
            if (lock != null) {
                lock.unlock(task.getSessionId(), owner);
            }
        }
    }

    private DiagnosisOutcome diagnose(Task task, String promptOverride) {
        GraphChatService graphChat = graphChatProvider == null ? null : graphChatProvider.getIfAvailable();
        if (graphChat == null) {
            return new DiagnosisOutcome("（诊断服务未装配）", "error", false);
        }
        String prompt = promptOverride == null || promptOverride.isBlank() ? task.getInput() : promptOverride;
        List<String> lines = graphChat.handleMessageStream(
                        task.getUserId(), task.getSessionId(), prompt,
                        task.getTerminalSessionId(), task.getAgentName(), null, task.getId())
                .collectList()
                .block(Duration.ofMinutes(5));
        if (lines == null || lines.isEmpty()) {
            return new DiagnosisOutcome("（诊断未返回内容）", "empty", false);
        }
        String answer = "";
        String error = "";
        String stopReason = "completed";
        for (String line : lines) {
            try {
                JSONObject event = JSON.parseObject(line);
                if (event == null) {
                    continue;
                }
                if (GraphStateKeys.EVENT_DONE.equals(event.getString("event"))) {
                    answer = event.getString("content");
                    String reason = event.getString("stopReason");
                    if (reason != null && !reason.isBlank()) {
                        stopReason = reason;
                    }
                } else if (GraphStateKeys.EVENT_ERROR.equals(event.getString("event"))) {
                    error = event.getString("content");
                }
            } catch (Exception ignored) {
                // 非 JSON 行（心跳等）忽略
            }
        }
        if (answer != null && !answer.isBlank()) {
            // 预算到顶、工具次数到顶、token 到顶都不是“诊断完成”。
            boolean completed = "completed".equalsIgnoreCase(stopReason);
            return new DiagnosisOutcome(answer, stopReason, completed);
        }
        String fallback = error == null || error.isBlank() ? "（诊断未返回文本）" : "（诊断失败：" + error + "）";
        return new DiagnosisOutcome(fallback, error == null || error.isBlank() ? "empty" : "error", false);
    }

    /**
     * 诊断不完整：只出报告，不生成变更单，也不创建审批单。
     * 任务停在“诊断不完整”，用户可以续查一次或取消。
     */
    private void finishIncomplete(Task task) {
        TaskReport report = reportGenerator.generate(task, null, null, null, null);
        report.setId(UUID.randomUUID().toString());
        TaskReportRepository reportRepository = reportRepositoryProvider == null
                ? null : reportRepositoryProvider.getIfAvailable();
        if (reportRepository != null) {
            try {
                reportRepository.save(report);
            } catch (Exception e) {
                log.warn("[workflow] 诊断不完整报告落库失败 task={}: {}", task.getId(), e.getMessage());
            }
        }
        taskService.saveResult(task.getId(), task.getDiagnosis(), null, report.getId());
        event(task.getId(), TaskEventType.REPORTED, payload(
                "reportId", report.getId(), "status", TaskStatus.DIAGNOSIS_INCOMPLETE.name()));
    }

    private record DiagnosisOutcome(String answer, String stopReason, boolean completed) {
    }

    private String continuationPrompt(Task task) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("继续诊断上一轮没有查清的问题。\n");
        if (task.getDiagnosis() != null && !task.getDiagnosis().isBlank()) {
            prompt.append("上一轮结论：\n").append(task.getDiagnosis()).append("\n");
        }
        try {
            var evidence = evidenceRepositoryProvider == null ? null
                    : evidenceRepositoryProvider.getIfAvailable();
            if (evidence != null) {
                var rows = evidence.listByTask(task.getId());
                if (rows != null && !rows.isEmpty()) {
                    prompt.append("已收集证据：\n");
                    for (var e : rows) {
                        prompt.append("- ").append(e.getCommand() == null ? "" : e.getCommand())
                                .append(" -> ").append(e.getSummary() == null ? "" : e.getSummary())
                                .append("\n");
                    }
                }
            }
        } catch (Exception e) {
            log.warn("[workflow] 读取续查证据失败 task={}: {}", task.getId(), e.getMessage());
        }
        prompt.append("只补缺失信息，不要重复执行已经查过的命令；仍然只读。");
        return prompt.toString();
    }

    private void rejectBlockedCommands(ChangeRequest change) {
        for (ChangeStep step : change.getSteps()) {
            CommandGuard.Verdict verdict = CommandGuard.inspect(step.getCommand());
            if (verdict.level() == CommandGuard.Level.BLOCK) {
                throw new IllegalArgumentException("CHANGE_CONTAINS_BLOCKED_COMMAND: seq="
                        + step.getSeq() + " " + verdict.reason());
            }
        }
        for (ChangeStep step : change.getRollbackSteps()) {
            CommandGuard.Verdict verdict = CommandGuard.inspect(step.getCommand());
            if (verdict.level() == CommandGuard.Level.BLOCK) {
                throw new IllegalArgumentException("ROLLBACK_CONTAINS_BLOCKED_COMMAND: seq="
                        + step.getSeq() + " " + verdict.reason());
            }
        }
    }

    private TaskContract contract(Task task) {
        String input = task.getInput() == null ? "" : task.getInput();
        boolean changeIntent = containsAny(input, "变更", "重启", "清理", "扩容", "修改", "删除", "修复", "恢复");
        return TaskContract.builder()
                .action(changeIntent ? "CHANGE" : "DIAGNOSE")
                .target(task.getTerminalSessionId())
                .risk(changeIntent ? "CONFIRM" : "READ_ONLY")
                .evidenceNeeded(List.of("SSH"))
                .diagnosisAttempt(task.getContract() == null ? 0 : task.getContract().getDiagnosisAttempt())
                .build();
    }

    /**
     * 提交一张变更单：校验 → 风险 → planHash → 落库 → 审批单。
     * <p>诊断自动生成与模板生成共用这一条路径，避免两套校验。</p>
     */
    public ChangeRequest submitChange(String taskId, ChangeRequest change) {
        Task task = taskService.get(taskId);
        if (task.getStatus() != TaskStatus.DIAGNOSED) {
            throw new IllegalStateException("TASK_NOT_DIAGNOSED: " + task.getStatus());
        }
        if (change == null) {
            throw new IllegalArgumentException("change is null");
        }
        change.setTaskId(taskId);
        if (change.getId() == null || change.getId().isBlank()) {
            change.setId(UUID.randomUUID().toString());
        }
        planValidator.validateForApproval(change);
        rejectBlockedCommands(change);
        change.setRisk(riskAssessor.assess(change));
        change.setStatus(ChangeStatus.RISK_ASSESSED);
        change.setPlanHash(ChangePlanHasher.hash(change));
        change.setCreatedAt(change.getCreatedAt() == null ? new Date() : change.getCreatedAt());
        change.setUpdatedAt(new Date());
        changeRepository.save(change);

        event(taskId, TaskEventType.CHANGE_DRAFTED, payload(
                "changeId", change.getId(), "risk", name(change.getRisk()),
                "planHash", change.getPlanHash()));
        event(taskId, TaskEventType.RISK_ASSESSED, payload("risk", name(change.getRisk())));
        taskService.saveResult(taskId, task.getDiagnosis(), change.getId(), null);
        transition(taskId, TaskStatus.CHANGE_DRAFTED, TaskEventType.CHANGE_DRAFTED,
                payload("changeId", change.getId()));

        // 一律走整单审批；不再根据历史 ALLOW_SESSION 自动执行。
        Date expiresAt = new Date(System.currentTimeMillis() + approvalTtlSeconds * 1000L);
        ApprovalRequest approval = approvalService.request(taskId, change.getId(),
                task.getUserId(), change.getPlanHash(), expiresAt);
        change.setApprovalId(approval.getId());
        change.setStatus(ChangeStatus.PENDING_APPROVAL);
        change.setExpiresAt(expiresAt);
        changeRepository.save(change);
        transition(taskId, TaskStatus.PENDING_APPROVAL, TaskEventType.NEED_APPROVAL,
                payload("approvalId", approval.getId(), "changeId", change.getId()));
        return change;
    }

    /** 从预置模板创建变更单；模板只是预填计划，仍然走校验和审批。 */
    public ChangeRequest createFromTemplate(String taskId, String templateId) {
        ChangeTemplate template = templateService.get(templateId)
                .orElseThrow(() -> new IllegalArgumentException("TEMPLATE_NOT_FOUND: " + templateId));
        List<ChangeStep> steps = new ArrayList<>();
        int seq = 1;
        for (String command : template.getSteps()) {
            steps.add(ChangeStep.builder()
                    .id(UUID.randomUUID().toString())
                    .seq(seq++)
                    .command(command)
                    .description(template.getName())
                    .build());
        }
        List<ChangeStep> rollback = new ArrayList<>();
        seq = 1;
        for (String command : template.getRollbackSteps()) {
            rollback.add(ChangeStep.builder()
                    .id(UUID.randomUUID().toString())
                    .seq(seq++)
                    .command(command)
                    .description(template.getName() + " rollback")
                    .build());
        }
        List<VerificationCheck> checks = new ArrayList<>();
        int checkSeq = 1;
        for (String target : template.getVerificationChecks()) {
            checks.add(VerificationCheck.builder()
                    .id("c" + checkSeq++)
                    .type(CheckType.COMMAND)
                    .target(target)
                    .expected("")
                    .timeoutMs(30_000)
                    .onFail(OnFail.ROLLBACK)
                    .build());
        }
        ChangeRequest change = ChangeRequest.builder()
                .id(UUID.randomUUID().toString())
                .taskId(taskId)
                .target(template.getTarget())
                .action(template.getId())
                .steps(steps)
                .rollbackSteps(rollback)
                .verification(VerificationPlan.builder().checks(checks).build())
                .impact(List.of("template:" + template.getId()))
                .status(ChangeStatus.DRAFT)
                .createdAt(new Date())
                .updatedAt(new Date())
                .build();
        return submitChange(taskId, change);
    }

    // ------------------------------------------------------------------
    // 执行 / 验证 / 回滚
    // ------------------------------------------------------------------

    private void executionPhase(String approvalId) {
        ApprovalRequest approval = approvalService.get(approvalId);
        ChangeRequest change = changeRepository.findById(approval.getChangeId());
        Task task = taskService.get(approval.getTaskId());
        executionPhase(task, change, approval);
    }

    private void executionPhase(ChangeRequest change, ApprovalRequest approval) {
        executionPhase(taskService.get(change.getTaskId()), change, approval);
    }

    private void executionPhase(Task task, ChangeRequest change, ApprovalRequest approval) {
        if (task.getStatus() == TaskStatus.EXECUTING || task.getStatus() == TaskStatus.VERIFYING
                || task.getStatus() == TaskStatus.COMPLETED || task.getStatus() == TaskStatus.ROLLED_BACK
                || task.getStatus() == TaskStatus.CANCELLED || task.getStatus() == TaskStatus.FAILED) {
            log.info("[workflow] 任务已不在可执行状态，忽略重复执行 task={}, status={}",
                    task.getId(), task.getStatus());
            return;
        }
        if (change == null) {
            fail(task.getId(), "CHANGE_NOT_FOUND");
            return;
        }
        if (approval != null && approval.getPlanHash() != null && change.getPlanHash() != null
                && !approval.getPlanHash().equals(change.getPlanHash())) {
            fail(task.getId(), "PLAN_HASH_MISMATCH: 审批后计划被修改");
            return;
        }
        CommandExecutor executor = executor();
        ExecutionContext ctx = context(task, change);
        SessionLock lock = sessionLockProvider == null ? null : sessionLockProvider.getIfAvailable();
        String owner = "change:" + change.getId() + ":" + UUID.randomUUID();
        boolean locked = lock == null || lock.tryLock(task.getSessionId(), owner, Duration.ofMinutes(30));
        if (!locked) {
            // 重复回调/并发审批：另一个执行者已经拿到会话锁。
            // 这里只放弃本次执行，不能把正在执行的任务标失败。
            log.warn("[workflow] 会话正在执行另一个变更，忽略本次重复执行 task={}", task.getId());
            event(task.getId(), TaskEventType.MILESTONE, payload(
                    "ignored", "TASK_BUSY", "changeId", change.getId()));
            return;
        }
        Set<Integer> executed = new LinkedHashSet<>();
        try {
            transition(task.getId(), TaskStatus.EXECUTING, TaskEventType.EXECUTING,
                    payload("changeId", change.getId()));
            change.setStatus(ChangeStatus.EXECUTING);
            change.setUpdatedAt(new Date());
            changeRepository.save(change);

            List<ChangeStep> steps = new ArrayList<>(change.getSteps());
            steps.sort(Comparator.comparingInt(ChangeStep::getSeq));
            String failure = "";
            for (ChangeStep step : steps) {
                event(task.getId(), TaskEventType.STEP_STARTED, payload(
                        "changeId", change.getId(), "seq", step.getSeq(),
                        "command", step.getCommand()));
                CommandGuard.Verdict verdict = CommandGuard.inspect(step.getCommand());
                if (verdict.level() == CommandGuard.Level.BLOCK) {
                    failure = "STEP_BLOCKED seq=" + step.getSeq() + " " + verdict.reason();
                    event(task.getId(), TaskEventType.STEP_FINISHED, payload(
                            "seq", step.getSeq(), "status", "BLOCKED", "reason", verdict.reason()));
                    break;
                }
                ExecResult result = executor.execute(step.getId(), step.getCommand(),
                        Duration.ofSeconds(stepTimeoutSeconds), ctx);
                changeRepository.updateStepResult(change.getId(), step, result);
                event(task.getId(), TaskEventType.STEP_FINISHED, payload(
                        "seq", step.getSeq(), "exitCode", result.exitCode(),
                        "timedOut", result.timedOut(), "status", result.success() ? "SUCCESS" : "FAILED"));
                if (!result.success()) {
                    // 失败步骤也算“已执行”：它已经对机器产生了副作用，回滚必须包含它
                    executed.add(step.getSeq());
                    failure = "STEP_FAILED seq=" + step.getSeq() + " exit=" + result.exitCode()
                            + (result.timedOut() ? " timeout" : "");
                    break;
                }
                executed.add(step.getSeq());
            }

            if (!failure.isBlank()) {
                log.warn("[workflow] 变更执行失败 task={} change={} reason={}",
                        task.getId(), change.getId(), failure);
                rollbackAndFinish(task, change, approval, executed, executor, ctx, failure);
                return;
            }

            transition(task.getId(), TaskStatus.VERIFYING, TaskEventType.VERIFYING,
                    payload("changeId", change.getId()));
            change.setStatus(ChangeStatus.VERIFYING);
            change.setUpdatedAt(new Date());
            changeRepository.save(change);
            DefaultVerifier verifier = new DefaultVerifier(new CommandCheckRunner(executor, ctx));
            VerificationResult verification = verifier.verify(change.getId(), change.getVerification());
            changeRepository.saveVerification(verification);
            event(task.getId(), TaskEventType.VERIFIED, payload(
                    "status", name(verification.getStatus())));

            if (verification.getStatus() == VerificationStatus.FAIL
                    && shouldRollback(change.getVerification() == null ? null
                    : change.getVerification().getChecks(), verification)) {
                rollbackAndFinish(task, change, approval, executed, executor, ctx,
                        "VERIFY_FAILED");
                return;
            }
            if (verification.getStatus() == VerificationStatus.PASS) {
                finish(task, change, approval, verification, null, TaskStatus.COMPLETED);
            } else {
                // FAIL 但 onFail=ABORT，或 UNKNOWN：不自动回滚，按失败收口，转人工确认
                finish(task, change, approval, verification, null, TaskStatus.FAILED);
            }
        } catch (Exception e) {
            log.error("[workflow] 执行阶段异常 task={} change={}", task.getId(), change.getId(), e);
            rollbackAndFinish(task, change, approval, executed, executor, ctx,
                    "EXECUTION_ERROR: " + e.getMessage());
        } finally {
            if (lock != null) {
                lock.unlock(task.getSessionId(), owner);
            }
        }
    }

    private void rollbackAndFinish(Task task, ChangeRequest change, ApprovalRequest approval,
                                   Set<Integer> executed, CommandExecutor executor,
                                   ExecutionContext ctx, String reason) {
        event(task.getId(), TaskEventType.ROLLING_BACK, payload(
                "changeId", change.getId(), "reason", reason, "executed", executed));
        change.setStatus(ChangeStatus.ROLLING_BACK);
        change.setUpdatedAt(new Date());
        changeRepository.save(change);
        RollbackResult rollback = new DefaultRollbackExecutor(executor)
                .rollback(change, executed, ctx);
        if (rollback.getStatus() != RollbackStatus.ROLLED_BACK) {
            change.setStatus(ChangeStatus.ROLLBACK_FAILED);
            changeRepository.save(change);
        }
        event(task.getId(), rollback.getStatus() == RollbackStatus.ROLLED_BACK
                        ? TaskEventType.ROLLED_BACK : TaskEventType.ROLLBACK_FAILED,
                payload("changeId", change.getId(), "failures", rollback.getFailures()));
        TaskStatus target = rollback.getStatus() == RollbackStatus.ROLLED_BACK && !executed.isEmpty()
                ? TaskStatus.ROLLED_BACK : TaskStatus.FAILED;
        finish(task, change, approval, null, rollback, target);
    }

    private boolean shouldRollback(List<VerificationCheck> checks, VerificationResult result) {
        if (checks == null || result == null || result.getDetails() == null) {
            return false;
        }
        for (CheckResult detail : result.getDetails()) {
            if (detail.getStatus() != VerificationStatus.FAIL) {
                continue;
            }
            for (VerificationCheck check : checks) {
                if (check.getId() != null && check.getId().equals(detail.getCheckId())
                        && check.getOnFail() != null
                        && check.getOnFail().name().equals("ROLLBACK")) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------
    // 收口 / 报告 / 知识
    // ------------------------------------------------------------------

    private void finish(Task task, ChangeRequest change, ApprovalRequest approval,
                        VerificationResult verification, RollbackResult rollback,
                        TaskStatus target) {
        Task current = taskService.get(task.getId());
        EvidenceRepository evidenceRepository = evidenceRepositoryProvider == null
                ? null : evidenceRepositoryProvider.getIfAvailable();
        if (evidenceRepository != null) {
            try {
                current.setEvidence(evidenceRepository.listByTask(current.getId()));
            } catch (Exception e) {
                log.warn("[workflow] 读取证据失败 task={}: {}", current.getId(), e.getMessage());
            }
        }
        TaskReport report = reportGenerator.generate(current, change, approval, verification, rollback);
        report.setId(UUID.randomUUID().toString());
        if (change != null) {
            // 变更单状态跟随任务收口；拒绝/过期/取消/回滚失败保留更具体的原因
            switch (target) {
                case COMPLETED -> change.setStatus(ChangeStatus.COMPLETED);
                case ROLLED_BACK -> change.setStatus(ChangeStatus.ROLLED_BACK);
                case CANCELLED -> change.setStatus(ChangeStatus.CANCELLED);
                case FAILED -> {
                    if (change.getStatus() != ChangeStatus.REJECTED
                            && change.getStatus() != ChangeStatus.EXPIRED
                            && change.getStatus() != ChangeStatus.CANCELLED
                            && change.getStatus() != ChangeStatus.ROLLBACK_FAILED) {
                        change.setStatus(ChangeStatus.FAILED);
                    }
                }
                default -> {
                }
            }
            change.setUpdatedAt(new Date());
            try {
                changeRepository.save(change);
            } catch (Exception e) {
                log.warn("[workflow] 变更单状态落库失败 change={}: {}", change.getId(), e.getMessage());
            }
        }
        TaskReportRepository reportRepository = reportRepositoryProvider == null
                ? null : reportRepositoryProvider.getIfAvailable();
        if (reportRepository != null) {
            try {
                reportRepository.save(report);
            } catch (Exception e) {
                log.warn("[workflow] 报告落库失败 task={}: {}", current.getId(), e.getMessage());
            }
        }
        taskService.saveResult(current.getId(), current.getDiagnosis(),
                change == null ? null : change.getId(), report.getId());

        Task refreshed = taskService.get(current.getId());
        if (!refreshed.getStatus().isTerminal() && refreshed.getStatus().canTransitionTo(target)) {
            taskService.transition(current.getId(), target);
        }
        event(current.getId(), TaskEventType.REPORTED, payload(
                "reportId", report.getId(), "status", target.name()));

        TaskMetrics metrics = metrics();
        if (metrics != null) {
            if (target == TaskStatus.COMPLETED) {
                metrics.taskCompleted();
            } else {
                metrics.taskFailed();
            }
            if (rollback != null) {
                metrics.rollback();
            }
        }

        KnowledgeService knowledge = knowledgeServiceProvider == null
                ? null : knowledgeServiceProvider.getIfAvailable();
        if (knowledge != null) {
            try {
                knowledge.draftFromReport(report);
            } catch (Exception e) {
                log.warn("[workflow] 知识草稿生成失败 task={}: {}", current.getId(), e.getMessage());
            }
        }
    }

    private void fail(String taskId, String message) {
        try {
            Task task = taskService.get(taskId);
            event(taskId, TaskEventType.MILESTONE, payload("error", message));
            finish(task, changeRepository.findByTask(taskId), approvalOf(changeRepository.findByTask(taskId)),
                    null, null, TaskStatus.FAILED);
        } catch (Exception e) {
            log.error("[workflow] 失败收口异常 task={} message={}", taskId, message, e);
        }
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------

    private void transition(String taskId, TaskStatus target, TaskEventType eventType,
                            Map<String, Object> payload) {
        taskService.transition(taskId, target);
        event(taskId, eventType, payload);
    }

    private void event(String taskId, TaskEventType type, Map<String, Object> payload) {
        if (eventService == null) {
            return;
        }
        try {
            eventService.append(taskId, type, JSON.toJSONString(payload == null ? Map.of() : payload));
        } catch (Exception e) {
            log.warn("[workflow] 事件写入失败 task={} type={}: {}", taskId, type, e.getMessage());
        }
    }

    private Map<String, Object> payload(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }

    private CommandExecutor executor() {
        CommandExecutor executor = executorProvider == null ? null : executorProvider.getIfAvailable();
        if (executor == null) {
            throw new IllegalStateException("COMMAND_EXECUTOR_NOT_AVAILABLE");
        }
        return executor;
    }

    private ExecutionContext context(Task task, ChangeRequest change) {
        return new ExecutionContext(task.getTerminalSessionId(), task.getId(),
                change == null ? "" : change.getId(), task.getUserId());
    }

    private ApprovalRequest approvalOf(ChangeRequest change) {
        if (change == null || change.getApprovalId() == null || change.getApprovalId().isBlank()) {
            return null;
        }
        try {
            return approvalService.get(change.getApprovalId());
        } catch (Exception e) {
            return null;
        }
    }

    private TaskMetrics metrics() {
        return taskMetricsProvider == null ? null : taskMetricsProvider.getIfAvailable();
    }

    private void metrics(java.util.function.Consumer<TaskMetrics> action) {
        TaskMetrics metrics = metrics();
        if (metrics != null) {
            action.accept(metrics);
        }
    }

    private void submit(Runnable job) {
        Runnable guarded = () -> {
            try {
                job.run();
            } catch (Throwable t) {
                log.error("[workflow] 异步任务异常", t);
            }
        };
        ThreadPoolExecutor pool = threadPoolProvider == null ? null : threadPoolProvider.getIfAvailable();
        if (pool != null) {
            pool.execute(guarded);
            return;
        }
        Thread thread = new Thread(guarded, "task-workflow");
        thread.setDaemon(true);
        thread.start();
    }

    private boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private String name(Enum<?> value) {
        return value == null ? "" : value.name();
    }
}