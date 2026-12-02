package com.shiyi.domain.agent.service.route;

import java.util.List;
import java.util.Locale;

/**
 * 写意图检测：只做“是否可能改动机器”的保守判断，不负责具体命令安全。
 *
 * <p>它的作用是把一句话尽早分到任务链路。误判成写操作最多多走一次诊断，
 * 误判成只读则可能让写请求留在对话里，所以这里宁可多报。</p>
 */
public final class WriteIntentDetector {

    private static final List<String> WRITE_WORDS = List.of(
            "重启", "启动", "停止", "关闭", "清理", "删除", "删掉", "修改", "改成", "改一下",
            "配置", "部署", "安装", "卸载", "回滚", "恢复", "扩容", "缩容", "修复", "执行",
            "运行", "杀掉", "结束进程", "迁移", "替换", "更新", "升级", "降级", "挂载", "卸载",
            "restart", "start", "stop", "reload", "rm ", "mv ", "cp ", "chmod", "chown",
            "systemctl", "service ", "docker ", "kubectl ", "apt ", "yum ", "dnf ",
            "sed -i", "truncate", "kill ", "pkill", "drop ", "delete ", "update ", "install ",
            "deploy", "rollback", "restore"
    );

    private WriteIntentDetector() {
    }

    public static boolean looksLikeWrite(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String text = message.toLowerCase(Locale.ROOT);
        for (String word : WRITE_WORDS) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }
}