package com.shiyi.domain.template.service;

import com.shiyi.domain.template.model.entity.ChangeTemplate;

import java.util.List;
import java.util.Optional;

public interface ChangeTemplateService {

    List<ChangeTemplate> list();

    Optional<ChangeTemplate> get(String id);

    void save(ChangeTemplate template);
}