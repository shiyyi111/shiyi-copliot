package com.shiyi.trigger.http;

import com.shiyi.domain.template.model.entity.ChangeTemplate;
import com.shiyi.domain.template.service.ChangeTemplateService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 变更模板（文件型，跟代码一起版本化）。
 */
@RestController
@RequestMapping("/api/change-templates")
public class ChangeTemplateController {

    private final ChangeTemplateService templateService;

    public ChangeTemplateController(ChangeTemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping
    public List<ChangeTemplate> list() {
        return templateService.list();
    }

    @GetMapping("/{templateId}")
    public ChangeTemplate get(@PathVariable String templateId) {
        return templateService.get(templateId).orElse(null);
    }
}