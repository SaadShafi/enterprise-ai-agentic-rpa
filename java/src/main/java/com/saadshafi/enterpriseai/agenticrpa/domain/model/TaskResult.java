package com.saadshafi.enterpriseai.agenticrpa.domain.model;

import java.util.List;

/** Outcome returned to callers and written to the audit trail. */
public record TaskResult(
        String subjectId,
        double score,
        RiskLevel riskLevel,
        List<String> reasons,
        String modelVersion) {

    public TaskResult {
        reasons = reasons == null ? List.of() : List.copyOf(reasons);
    }
}
