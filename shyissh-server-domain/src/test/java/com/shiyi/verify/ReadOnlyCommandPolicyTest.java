package com.shiyi.verify;

import com.shiyi.domain.agent.service.tool.guard.ReadOnlyCommandPolicy;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 对话只读策略：只读命令放行，写命令和 shell 组合拒绝。
 */
public class ReadOnlyCommandPolicyTest {

    @Test
    public void shouldAllowSimpleReadOnlyCommands() {
        assertTrue(ReadOnlyCommandPolicy.check("df -h").allowed());
        assertTrue(ReadOnlyCommandPolicy.check("free -m").allowed());
        assertTrue(ReadOnlyCommandPolicy.check("systemctl status nginx").allowed());
        assertTrue(ReadOnlyCommandPolicy.check("journalctl -u nginx -n 50").allowed());
        assertTrue(ReadOnlyCommandPolicy.check("ps aux | grep nginx").allowed());
    }

    @Test
    public void shouldRejectWriteCommands() {
        assertFalse(ReadOnlyCommandPolicy.check("systemctl restart nginx").allowed());
        assertFalse(ReadOnlyCommandPolicy.check("rm -rf /var/log").allowed());
        assertFalse(ReadOnlyCommandPolicy.check("docker restart nginx").allowed());
        assertFalse(ReadOnlyCommandPolicy.check("sed -i 's/a/b/' /etc/hosts").allowed());
    }

    @Test
    public void shouldRejectShellCombination() {
        assertFalse(ReadOnlyCommandPolicy.check("cat /etc/passwd; rm -rf /tmp/x").allowed());
        assertFalse(ReadOnlyCommandPolicy.check("cat /etc/passwd > /tmp/x").allowed());
        assertFalse(ReadOnlyCommandPolicy.check("echo $(rm -rf /tmp/x)").allowed());
    }
}