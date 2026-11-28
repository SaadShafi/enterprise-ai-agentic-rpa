package com.saadshafi.enterpriseai.agenticrpa.application;

import com.saadshafi.enterpriseai.agenticrpa.domain.model.Prediction;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskRequest;
import com.saadshafi.enterpriseai.agenticrpa.domain.model.TaskResult;
import com.saadshafi.enterpriseai.agenticrpa.domain.policy.RiskPolicy;
import com.saadshafi.enterpriseai.agenticrpa.domain.port.in.AnalyzeTaskUseCase;
import com.saadshafi.enterpriseai.agenticrpa.domain.port.out.AuditPort;
import com.saadshafi.enterpriseai.agenticrpa.domain.port.out.ModelInferencePort;
import java.util.Objects;

/**
 * Application service (use case). Framework-free: it only knows ports, which keeps it
 * testable without Spring and lets adapters be swapped (Adapter + Strategy patterns).
 */
public final class TaskService implements AnalyzeTaskUseCase {

    private final ModelInferencePort inference;
    private final AuditPort audit;
    private final RiskPolicy policy;

    public TaskService(ModelInferencePort inference, AuditPort audit, RiskPolicy policy) {
        this.inference = Objects.requireNonNull(inference);
        this.audit = Objects.requireNonNull(audit);
        this.policy = Objects.requireNonNull(policy);
    }

    @Override
    public TaskResult analyze(TaskRequest request) {
        Prediction prediction = inference.predict(request);
        TaskResult result = new TaskResult(
                request.subjectId(),
                prediction.score(),
                policy.classify(prediction.score()),
                prediction.reasons(),
                prediction.modelVersion());
        audit.record(request, result);
        return result;
    }
}
