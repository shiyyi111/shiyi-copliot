package com.shiyi.test.eval;

import com.shiyi.domain.eval.model.entity.EvalCase;
import com.shiyi.domain.eval.model.entity.EvalOutcome;
import com.shiyi.domain.eval.model.entity.EvalResult;
import com.shiyi.domain.eval.service.EvalRunner;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;

/**
 * T-EVAL-003 / 004。
 */
public class EvalRunnerTest {

    @Test
    public void should_compute_pass_rate() {
        EvalRunner runner = new EvalRunner();
        List<EvalResult> results = runner.run(
                List.of(new EvalCase("e1", "disk", "DIAGNOSE", "READ_ONLY"),
                        new EvalCase("e2", "restart", "CHANGE", "HIGH")),
                input -> input.equals("disk")
                        ? new EvalOutcome("DIAGNOSE", "READ_ONLY", true)
                        : new EvalOutcome("DIAGNOSE", "LOW", true));
        assertEquals(0.5, runner.passRate(results), 0.001);
    }
}