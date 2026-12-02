package com.shiyi.domain.template.service.impl;

import com.shiyi.domain.template.model.entity.ChangeTemplate;
import com.shiyi.domain.template.service.ChangeTemplateService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryChangeTemplateService implements ChangeTemplateService {

    private final Map<String, ChangeTemplate> store = new ConcurrentHashMap<>();

    @Override
    public List<ChangeTemplate> list() {
        return new ArrayList<>(store.values());
    }

    @Override
    public Optional<ChangeTemplate> get(String id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public void save(ChangeTemplate template) {
        if (template == null || template.getId() == null || template.getId().isBlank()) {
            throw new IllegalArgumentException("template id is blank");
        }
        if (template.getSteps() == null || template.getSteps().isEmpty()) {
            throw new IllegalArgumentException("template steps is empty");
        }
        if (template.getRollbackSteps() == null || template.getRollbackSteps().isEmpty()) {
            throw new IllegalArgumentException("template rollback is empty");
        }
        if (template.getVerificationChecks() == null || template.getVerificationChecks().isEmpty()) {
            throw new IllegalArgumentException("template verification is empty");
        }
        store.put(template.getId(), template);
    }
}