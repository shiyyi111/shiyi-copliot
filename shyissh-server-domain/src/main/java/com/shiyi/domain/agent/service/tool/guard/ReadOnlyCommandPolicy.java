package com.shiyi.domain.agent.service.tool.guard;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 对话链路的只读命令策略。
 *
 * <p>命令守卫解决的是“这条命令危不危险”，这里解决的是“这条命令能不能改动机器”。
 * 两者不能互相替代：{@code systemctl restart nginx} 在危险分级里可以走人工确认，
 * 但对话链路根本不应该执行它——变更必须进任务，由整单计划、审批、验证和回滚承接。</p>
 *
 * <p>策略刻意保守：只放行明确的只读命令；带管道、重定向、命令替换、脚本解释器的命令一律拒绝。
 * 漏放行只是让用户换一种查法，错放行则可能直接改机器。</p>
 */
public final class ReadOnlyCommandPolicy {

    private static final Set<String> SIMPLE_READ_ONLY = Set.of(
            "ls", "cat", "head", "tail", "grep", "egrep", "fgrep", "zgrep", "zcat",
            "wc", "sort", "uniq", "cut", "tr", "nl", "column", "stat", "file", "readlink",
            "realpath", "basename", "dirname", "df", "du", "free", "ps", "pstree", "top",
            "htop", "uptime", "date", "uname", "hostname", "whoami", "id", "w", "who",
            "journalctl", "dmesg", "ss", "netstat", "lsof", "vmstat", "iostat", "mpstat",
            "sar", "pidstat", "lsblk", "blkid", "echo", "printf"
    );

    private static final Set<String> SYSTEMCTL_READ = Set.of(
            "status", "show", "cat", "list-units", "list-unit-files", "list-timers",
            "is-active", "is-enabled", "is-failed"
    );

    private static final Set<String> DOCKER_READ = Set.of(
            "ps", "logs", "inspect", "stats", "images", "version", "info", "top", "port", "diff"
    );

    private static final Set<String> KUBECTL_READ = Set.of(
            "get", "describe", "logs", "top", "explain", "version", "api-resources"
    );

    private static final Set<String> GIT_READ = Set.of("status", "log", "diff", "show", "remote");

    private static final List<String> SHELL_META = List.of(
            ";", "&&", "||", ">", "<", "`", "$(", "${", "\n", "\r", "&"
    );

    private ReadOnlyCommandPolicy() {
    }

    public static Decision check(String command) {
        if (command == null || command.isBlank()) {
            return Decision.deny("空命令");
        }
        String text = command.strip();
        for (String meta : SHELL_META) {
            if (text.contains(meta)) {
                return Decision.deny("只读模式不允许重定向、命令串联或命令替换");
            }
        }
        // 管道只有在两侧都有空白时才按“多个只读命令”处理；无空白的竖线可能是 shell 拼接或正则。
        if (text.contains("|")) {
            if (!text.contains(" | ")) {
                return Decision.deny("管道必须写成“命令 | 命令”的形式");
            }
            for (String segment : text.split("\\s+\\|\\s+")) {
                Decision decision = checkSingle(segment);
                if (!decision.allowed()) {
                    return decision;
                }
            }
            return Decision.allow();
        }
        return checkSingle(text);
    }

    private static Decision checkSingle(String command) {
        String text = command == null ? "" : command.strip();
        if (text.isEmpty()) {
            return Decision.deny("空命令");
        }
        String[] tokens = text.split("\\s+");
        if (tokens.length == 0) {
            return Decision.deny("空命令");
        }
        String head = basename(tokens[0]).toLowerCase(Locale.ROOT);
        if ("sudo".equals(head) || "env".equals(head) || "xargs".equals(head)
                || "bash".equals(head) || "sh".equals(head) || "zsh".equals(head)
                || "python".equals(head) || "python3".equals(head) || "perl".equals(head)
                || "ruby".equals(head) || "node".equals(head) || "php".equals(head)
                || "eval".equals(head) || "exec".equals(head) || "source".equals(head)) {
            return Decision.deny("只读模式不允许执行脚本或提权");
        }
        if ("find".equals(head)) {
            return findDecision(tokens);
        }
        if ("systemctl".equals(head)) {
            return tokens.length >= 2 && SYSTEMCTL_READ.contains(tokens[1].toLowerCase(Locale.ROOT))
                    ? Decision.allow() : Decision.deny("systemctl 只允许查看状态");
        }
        if ("service".equals(head)) {
            return tokens.length >= 3 && "status".equalsIgnoreCase(tokens[2])
                    ? Decision.allow() : Decision.deny("service 只允许 status");
        }
        if ("docker".equals(head) || "podman".equals(head)) {
            return tokens.length >= 2 && DOCKER_READ.contains(tokens[1].toLowerCase(Locale.ROOT))
                    ? Decision.allow() : Decision.deny("容器命令只允许查看状态和日志");
        }
        if ("kubectl".equals(head)) {
            return tokens.length >= 2 && KUBECTL_READ.contains(tokens[1].toLowerCase(Locale.ROOT))
                    ? Decision.allow() : Decision.deny("kubectl 只允许 get/describe/logs 等只读动作");
        }
        if ("git".equals(head)) {
            return tokens.length >= 2 && GIT_READ.contains(tokens[1].toLowerCase(Locale.ROOT))
                    ? Decision.allow() : Decision.deny("git 只允许查看状态和历史");
        }
        if ("nginx".equals(head) || "apachectl".equals(head) || "httpd".equals(head)) {
            return tokens.length >= 2 && ("-t".equals(tokens[1]) || "-T".equals(tokens[1]))
                    ? Decision.allow() : Decision.deny("Web 服务只允许配置语法检查");
        }
        if ("crontab".equals(head)) {
            return tokens.length == 2 && "-l".equals(tokens[1])
                    ? Decision.allow() : Decision.deny("crontab 只允许 -l");
        }
        if ("ip".equals(head)) {
            return ipDecision(tokens);
        }
        if (SIMPLE_READ_ONLY.contains(head)) {
            return Decision.allow();
        }
        return Decision.deny("命令不在只读白名单内");
    }

    private static Decision findDecision(String[] tokens) {
        for (String token : tokens) {
            String t = token.toLowerCase(Locale.ROOT);
            if (t.equals("-delete") || t.equals("-exec") || t.equals("-execdir")
                    || t.equals("-ok") || t.equals("-okdir") || t.startsWith("-fprint")
                    || t.equals("-fls")) {
                return Decision.deny("find 不允许删除或执行动作");
            }
        }
        return Decision.allow();
    }

    private static Decision ipDecision(String[] tokens) {
        if (tokens.length < 2) {
            return Decision.allow();
        }
        String object = tokens[1].toLowerCase(Locale.ROOT);
        if (!Set.of("addr", "address", "route", "link", "neigh", "neighbor").contains(object)) {
            return Decision.deny("ip 只允许查看地址、路由和链路");
        }
        if (tokens.length == 2) {
            return Decision.allow();
        }
        String action = tokens[2].toLowerCase(Locale.ROOT);
        return ("show".equals(action) || "list".equals(action) || "get".equals(action))
                ? Decision.allow() : Decision.deny("ip 只允许 show/list");
    }

    private static String basename(String token) {
        int slash = token.lastIndexOf('/');
        return slash >= 0 ? token.substring(slash + 1) : token;
    }

    public record Decision(boolean allowed, String reason) {
        static Decision allow() {
            return new Decision(true, "");
        }

        static Decision deny(String reason) {
            return new Decision(false, reason);
        }
    }
}