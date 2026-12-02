package com.shiyi.domain.eval.model.entity;

import java.util.List;

public record EvalCase(String id, String input, String expectedAction, String expectedRisk) {
}