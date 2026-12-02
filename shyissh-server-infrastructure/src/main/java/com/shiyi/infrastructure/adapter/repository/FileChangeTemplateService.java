package com.shiyi.infrastructure.adapter.repository;

import com.alibaba.fastjson.JSON;
import com.shiyi.domain.template.model.entity.ChangeTemplate;
import com.shiyi.domain.template.service.ChangeTemplateService;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

/**
 * 文件型变更模板：templates/change-templates.json。
 * 模板不进业务库，跟代码一起版本化。
 */
public class FileChangeTemplateService implements ChangeTemplateService {

    private final List<ChangeTemplate> templates;

    public FileChangeTemplateService() {
        this.templates = load();
    }

    @Override
    public List<ChangeTemplate> list() {
        return List.copyOf(templates);
    }

    @Override
    public Optional<ChangeTemplate> get(String id) {
        return templates.stream().filter(t -> t.getId().equals(id)).findFirst();
    }

    @Override
    public void save(ChangeTemplate template) {
        throw new UnsupportedOperationException("change templates are file-based; edit templates/change-templates.json");
    }

    private List<ChangeTemplate> load() {
        try (InputStream in = getClass().getClassLoader()
                .getResourceAsStream("templates/change-templates.json")) {
            if (in == null) {
                return List.of();
            }
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return JSON.parseArray(text, ChangeTemplate.class);
        } catch (Exception e) {
            return List.of();
        }
    }
}