package com.shiyi.test.template;

import com.shiyi.domain.template.model.entity.ChangeTemplate;
import com.shiyi.domain.template.service.impl.InMemoryChangeTemplateService;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * T-TPL-001 / 002。
 */
public class ChangeTemplateTest {

    private final InMemoryChangeTemplateService service = new InMemoryChangeTemplateService();

    @Test
    public void should_save_and_get_template() {
        service.save(ChangeTemplate.builder()
                .id("restart-nginx")
                .name("重启 nginx")
                .target("nginx")
                .steps(List.of("systemctl restart nginx"))
                .rollbackSteps(List.of("systemctl start nginx"))
                .verificationChecks(List.of("systemctl is-active nginx"))
                .build());
        assertTrue(service.get("restart-nginx").isPresent());
        assertEquals(1, service.list().size());
    }

    @Test(expected = IllegalArgumentException.class)
    public void should_reject_template_without_rollback() {
        service.save(ChangeTemplate.builder()
                .id("bad")
                .steps(List.of("echo x"))
                .verificationChecks(List.of("echo ok"))
                .build());
    }
}