package com.saadshafi.enterpriseai.agenticrpa.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.saadshafi.enterpriseai.agenticrpa.domain.model.Prediction;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.RiskLevel;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskRequest;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskResult;
import com.saadshafi.enterpriseai.agenticrpa.domain.policy.RiskPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TaskServiceTest {

    private final List<TaskResult> audited = new ArrayList<>();

    private TaskService serviceReturning(double score) {
        return new TaskService(
                request -> new Prediction(score, List.of("feature_a"), "test-1"),
                (request, result) -> audited.add(result),
                new RiskPolicy(0.5, 0.8));
    }

    @Test
    void classifiesHighScoresAsHighRiskAndAuditsTheDecision() {
        TaskResult result = serviceReturning(0.93).analyze(new TaskRequest("abc-123", Map.of("amount", 950.0)));

        assertThat(result.riskLevel()).isEqualTo(RiskLevel.HIGH);
        assertThat(result.modelVersion()).isEqualTo("test-1");
        assertThat(audited).containsExactly(result);
    }

    @Test
    void classifiesLowScoresAsLowRisk() {
        TaskResult result = serviceReturning(0.1).analyze(new TaskRequest("abc-123", Map.of()));

        assertThat(result.riskLevel()).isEqualTo(RiskLevel.LOW);
    }
}
