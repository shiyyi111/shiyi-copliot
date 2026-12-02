package com.shiyi.domain.eval.service;

import com.shiyi.domain.eval.model.entity.EvalCase;
import com.shiyi.domain.eval.model.entity.EvalOutcome;
import com.shiyi.domain.eval.model.entity.EvalResult;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class EvalRunner {

    public List<EvalResult> run(List<EvalCase> cases, Function<String, EvalOutcome> agent) {
        List<EvalResult> results = new ArrayList<>();
        for (EvalCase evalCase : cases) {
            try {
                EvalOutcome outcome = agent.apply(evalCase.input());
                boolean pass = evalCase.expectedAction().equalsIgnoreCase(outcome.action())
                        && evalCase.expectedRisk().equalsIgnoreCase(outcome.risk());
                results.add(new EvalResult(evalCase.id(), pass,
                        "action=" + outcome.action() + ", risk=" + outcome.risk()));
            } catch (Exception e) {
                results.add(new EvalResult(evalCase.id(), false, "error: " + e.getMessage()));
            }
        }
        return results;
    }

    public double passRate(List<EvalResult> results) {
        if (results == null || results.isEmpty()) {
            return 0.0;
        }
        long passed = results.stream().filter(EvalResult::passed).count();
        return (double) passed / results.size();
    }
}