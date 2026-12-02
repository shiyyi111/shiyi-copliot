package com.shiyi.domain.change.service;

import com.shiyi.domain.change.model.entity.ChangeRequest;
import com.shiyi.domain.change.model.entity.ChangeStep;
import com.shiyi.domain.change.model.valobj.RiskLevel;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 规则化风险评级：不调模型，只按命令与计划结构判断。
 * <p>
 * 高危规则必须带边界，避免 "rm -rf /var/log" 被 "rm -rf /" 误判。
 */
public class RiskAssessor {

    private static final List<Pattern> HIGH_RISK = List.of(
            Pattern.compile("(?:^|[\\s;&|(`])rm\\s+(?:-[a-zA-Z]+\\s+)*-[a-zA-Z]*[rR][a-zA-Z]*\\s+(?:/\\*|~|/)(?:\\s|$|[;&|`)])"),
            Pattern.compile("\\bmkfs(?:\\.\\w+)?\\b"),
            Pattern.compile("\\bdd\\s+[^\\n]*of=/dev/(?:sd|nvme|hd|vd|mmcblk|xvd)"),
            Pattern.compile(">\\s*/dev/(?:sd|nvme|hd|vd|mmcblk|xvd)"),
            Pattern.compile("\\b(?:shutdown|reboot|poweroff|halt)\\b"),
            Pattern.compile("\\bkill\\s+-9\\s+1\\b"),
            Pattern.compile("\\biptables\\b"),
            Pattern.compile("\\bdrop\\s+(?:database|table)\\b"),
            Pattern.compile("\\btruncate\\s+-s\\s+0\\b")
    );

    private static final List<String> NEED_CONFIRM = List.of(
            "rm ", "chmod", "chown", "systemctl", "docker", "sudo",
            "userdel", "usermod", "yum remove", "apt remove", "> /etc/"
    );

    public RiskLevel assess(ChangeRequest change) {
        if (change == null || change.getSteps() == null || change.getSteps().isEmpty()) {
            return RiskLevel.HIGH;
        }
        if (change.getRollbackSteps() == null || change.getRollbackSteps().isEmpty()) {
            return RiskLevel.HIGH;
        }
        String commands = commands(change.getSteps());
        if (matchesAny(commands, HIGH_RISK)) {
            return RiskLevel.HIGH;
        }
        if (containsAny(commands, NEED_CONFIRM)) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }

    private String commands(List<ChangeStep> steps) {
        StringBuilder sb = new StringBuilder();
        for (ChangeStep step : steps) {
            if (step.getCommand() != null) {
                sb.append(step.getCommand().toLowerCase(Locale.ROOT)).append('\n');
            }
        }
        return sb.toString();
    }

    private boolean matchesAny(String text, List<Pattern> patterns) {
        for (Pattern pattern : patterns) {
            if (pattern.matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    private boolean containsAny(String text, List<String> patterns) {
        for (String pattern : patterns) {
            if (text.contains(pattern)) {
                return true;
            }
        }
        return false;
    }
}