package com.shiyi.infrastructure.adapter.repository;

import com.alibaba.fastjson.JSON;
import com.shiyi.domain.change.adapter.ChangeRepository;
import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.change.model.valobj.ChangeStatus;
import com.shiyi.domain.change.model.valobj.RiskLevel;
import com.shiyi.domain.evidence.adapter.EvidenceRepository;
import com.shiyi.domain.evidence.model.entity.Evidence;
import com.shiyi.domain.evidence.model.valobj.EvidenceSource;
import com.shiyi.domain.execute.model.entity.ExecResult;
import com.shiyi.domain.report.adapter.TaskReportRepository;
import com.shiyi.domain.report.model.entity.TaskReport;
import com.shiyi.domain.verify.model.entity.VerificationPlan;
import com.shiyi.domain.verify.model.entity.VerificationResult;
import com.shiyi.domain.verify.model.valobj.VerificationStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * v1.2 变更/证据/验证/报告 JDBC 仓储。
 * <p>
 * 任务/审批已用 MyBatis；这里用 JdbcTemplate，减少大量重复 XML。
 */
public class CopilotJdbcRepository implements ChangeRepository, EvidenceRepository, TaskReportRepository {

    private final JdbcTemplate jdbc;

    public CopilotJdbcRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(ChangeRequest change) {
        String sql = """
                INSERT INTO change_request
                  (id, task_id, target, action, risk, status, plan_json, rollback_json, verification_json,
                   plan_hash, approval_id, expires_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE
                  risk=VALUES(risk), status=VALUES(status), plan_json=VALUES(plan_json),
                  rollback_json=VALUES(rollback_json), verification_json=VALUES(verification_json),
                  plan_hash=VALUES(plan_hash), approval_id=VALUES(approval_id),
                  expires_at=VALUES(expires_at), updated_at=CURRENT_TIMESTAMP
                """;
        jdbc.update(sql,
                change.getId(), change.getTaskId(), change.getTarget(), change.getAction(),
                name(change.getRisk()), name(change.getStatus()),
                JSON.toJSONString(change.getSteps()), JSON.toJSONString(change.getRollbackSteps()),
                JSON.toJSONString(change.getVerification()), change.getPlanHash(),
                change.getApprovalId(), ts(change.getExpiresAt()),
                ts(change.getCreatedAt() == null ? new Date() : change.getCreatedAt()), ts(new Date()));
        for (ChangeStep step : change.getSteps() == null ? List.<ChangeStep>of() : change.getSteps()) {
            jdbc.update("""
                    INSERT INTO change_step (id, change_id, seq, command, description, status)
                    VALUES (?, ?, ?, ?, ?, 'PENDING')
                    ON DUPLICATE KEY UPDATE command=VALUES(command), description=VALUES(description)
                    """, step.getId(), change.getId(), step.getSeq(), step.getCommand(), step.getDescription());
        }
    }

    @Override
    public ChangeRequest findById(String id) {
        List<ChangeRequest> list = jdbc.query("SELECT * FROM change_request WHERE id=?", changeMapper(), id);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public ChangeRequest findByTask(String taskId) {
        List<ChangeRequest> list = jdbc.query(
                "SELECT * FROM change_request WHERE task_id=? ORDER BY created_at DESC LIMIT 1",
                changeMapper(), taskId);
        return list.isEmpty() ? null : list.get(0);
    }

    @Override
    public void updateStepResult(String changeId, ChangeStep step, ExecResult result) {
        if (changeId == null || step == null || result == null) {
            return;
        }
        String status = result.success() ? "SUCCESS" : (result.timedOut() ? "TIMEOUT" : "FAILED");
        String digest = result.stdout() == null ? ""
                : result.stdout().substring(0, Math.min(result.stdout().length(), 2000));
        jdbc.update("""
                UPDATE change_step
                SET status=?, exit_code=?, output_digest=?,
                    started_at=COALESCE(started_at, NOW()), finished_at=NOW()
                WHERE change_id=? AND seq=?
                """, status, result.exitCode(), digest, changeId, step.getSeq());
    }

    @Override
    public java.util.Set<Integer> listExecutedSeqs(String changeId) {
        return new java.util.HashSet<>(jdbc.queryForList(
                "SELECT seq FROM change_step WHERE change_id=? AND status IN ('SUCCESS','FAILED','TIMEOUT')",
                Integer.class, changeId));
    }

    @Override
    public void save(Evidence evidence) {
        jdbc.update("""
                INSERT INTO task_evidence
                  (id, task_id, source, command, exit_code, summary, key_lines, confidence, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, evidence.getId(), evidence.getTaskId(), name(evidence.getSource()),
                evidence.getCommand(), evidence.getExitCode(), evidence.getSummary(),
                evidence.getKeyLines() == null ? null : JSON.toJSONString(evidence.getKeyLines()),
                evidence.getConfidence(),
                ts(evidence.getCreatedAt() == null ? new Date() : evidence.getCreatedAt()));
    }

    @Override
    public List<Evidence> listByTask(String taskId) {
        return jdbc.query("SELECT * FROM task_evidence WHERE task_id=? ORDER BY created_at", (rs, rowNum) -> {
            Evidence e = new Evidence();
            e.setId(rs.getString("id"));
            e.setTaskId(rs.getString("task_id"));
            e.setSource(EvidenceSource.valueOf(rs.getString("source")));
            e.setCommand(rs.getString("command"));
            e.setExitCode((Integer) rs.getObject("exit_code"));
            e.setSummary(rs.getString("summary"));
            String keyLines = rs.getString("key_lines");
            e.setKeyLines(keyLines == null ? null : JSON.parseArray(keyLines, String.class));
            e.setConfidence(rs.getBigDecimal("confidence") == null ? null : rs.getBigDecimal("confidence").doubleValue());
            e.setCreatedAt(date(rs.getTimestamp("created_at")));
            return e;
        }, taskId);
    }

    public void saveVerification(VerificationResult result) {
        if (result == null || result.getDetails() == null) {
            return;
        }
        for (var detail : result.getDetails()) {
            jdbc.update("""
                    INSERT INTO verification_result
                      (id, change_id, check_id, check_type, target, expected, actual, status, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, UUID.randomUUID().toString(), result.getChangeId(), detail.getCheckId(),
                    "", "", detail.getExpected(), detail.getActual(), name(detail.getStatus()), ts(new Date()));
        }
    }

    @Override
    public void save(TaskReport report) {
        jdbc.update("""
                INSERT INTO task_report (id, task_id, markdown, created_at)
                VALUES (?, ?, ?, ?)
                ON DUPLICATE KEY UPDATE markdown=VALUES(markdown)
                """, report.getId() == null ? UUID.randomUUID().toString() : report.getId(),
                report.getTaskId(), report.getMarkdown(),
                ts(report.getCreatedAt() == null ? new Date() : report.getCreatedAt()));
    }

    @Override
    public TaskReport findReportByTask(String taskId) {
        List<TaskReport> list = jdbc.query("SELECT * FROM task_report WHERE task_id=?", (rs, rowNum) ->
                TaskReport.builder()
                        .id(rs.getString("id"))
                        .taskId(rs.getString("task_id"))
                        .markdown(rs.getString("markdown"))
                        .createdAt(date(rs.getTimestamp("created_at")))
                        .build(), taskId);
        return list.isEmpty() ? null : list.get(0);
    }

    private RowMapper<ChangeRequest> changeMapper() {
        return (rs, rowNum) -> {
            ChangeRequest c = new ChangeRequest();
            c.setId(rs.getString("id"));
            c.setTaskId(rs.getString("task_id"));
            c.setTarget(rs.getString("target"));
            c.setAction(rs.getString("action"));
            c.setRisk(rs.getString("risk") == null || rs.getString("risk").isBlank()
                    ? null : RiskLevel.valueOf(rs.getString("risk")));
            c.setStatus(rs.getString("status") == null || rs.getString("status").isBlank()
                    ? null : ChangeStatus.valueOf(rs.getString("status")));
            c.setSteps(JSON.parseArray(rs.getString("plan_json"), ChangeStep.class));
            c.setRollbackSteps(JSON.parseArray(rs.getString("rollback_json"), ChangeStep.class));
            String v = rs.getString("verification_json");
            c.setVerification(v == null ? null : JSON.parseObject(v, VerificationPlan.class));
            c.setPlanHash(rs.getString("plan_hash"));
            c.setApprovalId(rs.getString("approval_id"));
            c.setExpiresAt(date(rs.getTimestamp("expires_at")));
            c.setCreatedAt(date(rs.getTimestamp("created_at")));
            c.setUpdatedAt(date(rs.getTimestamp("updated_at")));
            return c;
        };
    }

    private String name(Enum<?> value) {
        return value == null ? "" : value.name();
    }

    private Timestamp ts(Date date) {
        return date == null ? null : new Timestamp(date.getTime());
    }

    private Date date(Timestamp ts) {
        return ts == null ? null : new Date(ts.getTime());
    }
}