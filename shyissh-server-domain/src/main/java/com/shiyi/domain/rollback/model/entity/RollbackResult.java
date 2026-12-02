package com.shiyi.domain.rollback.model.entity;

import com.shiyi.domain.rollback.model.valobj.RollbackStatus;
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
public class RollbackResult {

    private String changeId;

    private RollbackStatus status;

    @Builder.Default
    private List<String> rolledBackSteps = new ArrayList<>();

    @Builder.Default
    private List<String> failures = new ArrayList<>();
}