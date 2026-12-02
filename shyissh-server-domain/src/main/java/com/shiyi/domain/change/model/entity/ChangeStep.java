package com.shiyi.domain.change.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ChangeStep {

    private String id;

    private int seq;

    private String command;

    private String description;
}