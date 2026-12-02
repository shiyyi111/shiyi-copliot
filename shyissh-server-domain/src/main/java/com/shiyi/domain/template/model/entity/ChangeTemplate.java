package com.shiyi.domain.template.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChangeTemplate {

    private String id;

    private String name;

    private String target;

    @Builder.Default
    private List<String> steps = new ArrayList<>();

    @Builder.Default
    private List<String> rollbackSteps = new ArrayList<>();

    @Builder.Default
    private List<String> verificationChecks = new ArrayList<>();
}