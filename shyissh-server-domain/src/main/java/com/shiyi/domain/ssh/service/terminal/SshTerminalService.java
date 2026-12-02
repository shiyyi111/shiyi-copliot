package com.shiyi.domain.ssh.service.terminal;

import com.shiyi.domain.ssh.adapter.port.ISshSessionPort;
import com.shiyi.domain.ssh.adapter.port.ITerminalSessionPort;
import com.shiyi.domain.ssh.model.entity.TerminalSessionEntity;
import com.shiyi.domain.ssh.service.ISshTerminalService;
import com.shiyi.domain.terminal.service.TerminalTtlPolicy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SSH终端领域服务实现
 * 遵循单一职责原则，将终端会话管理委托给基础设施层
 *
 * @author waissh dev
 */
@Slf4j
@Service
public class SshTerminalService implements ISshTerminalService {

    private final ISshSessionPort sshSessionService;
    private final ITerminalSessionPort terminalSessionService;

    /** 会话ID -> 终端会话实体 映射 */
    private final Map<String, TerminalSessionEntity> sessionCache = new ConcurrentHashMap<>();

    /** 终端空闲 TTL：为空时不清理（单测直接 new 的场景）。 */
    @Resource
    private ObjectProvider<TerminalTtlPolicy> ttlPolicyProvider;

    public SshTerminalService(ISshSessionPort sshSessionService,
                              ITerminalSessionPort terminalSessionService) {
        this.sshSessionService = sshSessionService;
        this.terminalSessionService = terminalSessionService;
    }

    @Override
    public TerminalSessionEntity openTerminal(String connectionId, int cols, int rows) {
        log.info("打开终端会话 connectionId={} cols={} rows={}", connectionId, cols, rows);

        // 1. 检查SSH连接是否已建立
        if (!sshSessionService.isConnected(connectionId)) {
            throw new IllegalStateException("SSH连接未建立，请先连接");
        }

        // 2. 清理同一 connectionId 的旧会话（基础设施层已关闭 channel，这里清理域层缓存）
        sessionCache.entrySet().removeIf(entry -> {
            if (connectionId.equals(entry.getValue().getConnectionId())) {
                log.info("清理旧终端会话缓存 sessionId={} connectionId={}", entry.getKey(), connectionId);
                return true;
            }
            return false;
        });

        // 3. 通过基础设施层打开终端会话
        String sessionId = terminalSessionService.openTerminal(connectionId, cols, rows);

        // 3. 创建并缓存会话实体
        TerminalSessionEntity entity = TerminalSessionEntity.builder()
                .sessionId(sessionId)
                .connectionId(connectionId)
                .cols(cols)
                .rows(rows)
                .status(1)
                .createdAt(LocalDateTime.now())
                .lastActiveAt(LocalDateTime.now())
                .build();

        sessionCache.put(sessionId, entity);
        log.info("终端会话创建成功 sessionId={}", sessionId);

        return entity;
    }

    @Override
    public String executeCommand(String sessionId, String command) {
        log.debug("执行命令 sessionId={} command={}", sessionId, command);

        // 1. 校验会话
        TerminalSessionEntity entity = sessionCache.get(sessionId);
        if (entity == null || !entity.isActive()) {
            throw new IllegalArgumentException("终端会话不存在或已关闭");
        }
        if (expired(entity)) {
            closeTerminal(sessionId);
            throw new IllegalArgumentException("终端会话空闲超时，已关闭");
        }

        // 2. 使用 executeCommandAndWait 等待命令执行完成
        //    超时时间 30 秒（大部分命令应该能在 30 秒内完成）
        String output = terminalSessionService.executeCommandAndWait(sessionId, command, 30000);

        // 3. 更新活跃时间
        entity.touch();

        log.debug("命令执行完成 sessionId={} outputLength={}", sessionId, output.length());

        return output;
    }

    @Override
    public void resizeTerminal(String sessionId, int cols, int rows) {
        log.debug("调整终端大小 sessionId={} cols={} rows={}", sessionId, cols, rows);

        TerminalSessionEntity entity = sessionCache.get(sessionId);
        if (entity == null || !entity.isActive()) {
            throw new IllegalArgumentException("终端会话不存在或已关闭");
        }

        terminalSessionService.resize(sessionId, cols, rows);

        entity.setCols(cols);
        entity.setRows(rows);
        entity.touch();
    }

    @Override
    public TerminalSessionEntity getTerminalSession(String sessionId) {
        TerminalSessionEntity entity = sessionCache.get(sessionId);
        if (entity != null && expired(entity)) {
            closeTerminal(sessionId);
            return null;
        }
        return entity;
    }

    @Override
    public void closeTerminal(String sessionId) {
        log.info("关闭终端会话 sessionId={}", sessionId);

        TerminalSessionEntity entity = sessionCache.remove(sessionId);
        if (entity != null) {
            terminalSessionService.closeSession(sessionId);
            log.info("终端会话已关闭 sessionId={}", sessionId);
        }
    }

    @Override
    public boolean sessionExists(String sessionId) {
        return sessionCache.containsKey(sessionId);
    }

    @Override
    public String readTerminal(String sessionId) {
        TerminalSessionEntity entity = sessionCache.get(sessionId);
        if (entity == null || !entity.isActive()) {
            throw new IllegalArgumentException("终端会话不存在或已关闭");
        }
        if (expired(entity)) {
            closeTerminal(sessionId);
            throw new IllegalArgumentException("终端会话空闲超时，已关闭");
        }
        return terminalSessionService.read(sessionId);
    }

    @Override
    public void writeTerminal(String sessionId, String input) {
        TerminalSessionEntity entity = sessionCache.get(sessionId);
        if (entity == null || !entity.isActive()) {
            throw new IllegalArgumentException("终端会话不存在或已关闭");
        }
        if (expired(entity)) {
            closeTerminal(sessionId);
            throw new IllegalArgumentException("终端会话空闲超时，已关闭");
        }
        terminalSessionService.write(sessionId, input);
        entity.touch();
    }

    /**
     * 定时清理空闲终端：没有它，TTL 只是配置项，不会真正释放 SSH 通道。
     */
    @Scheduled(fixedDelayString = "${app.terminal.cleanup-interval-ms:60000}")
    public void cleanupIdleTerminals() {
        for (Map.Entry<String, TerminalSessionEntity> entry : sessionCache.entrySet()) {
            if (expired(entry.getValue())) {
                log.info("[terminal] 空闲超时，关闭会话 sessionId={}", entry.getKey());
                closeTerminal(entry.getKey());
            }
        }
    }

    private boolean expired(TerminalSessionEntity entity) {
        TerminalTtlPolicy policy = ttlPolicyProvider == null ? null : ttlPolicyProvider.getIfAvailable();
        if (policy == null || entity == null || entity.getLastActiveAt() == null) {
            return false;
        }
        Instant last = entity.getLastActiveAt().atZone(ZoneId.systemDefault()).toInstant();
        return policy.expired(last, Instant.now());
    }

}