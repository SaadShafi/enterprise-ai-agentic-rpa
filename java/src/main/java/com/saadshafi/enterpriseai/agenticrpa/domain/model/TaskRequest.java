package com.saadshafi.enterpriseai.agenticrpa.domain.model;

import java.util.Map;
import java.util.Objects;

/**
 * Immutable domain request: the task to analyse and its numeric features.
 * Invariants are enforced here so no layer can build an invalid request.
 */
public record TaskRequest(String subjectId, Map<String, Double> features) {

    public static final int MAX_FEATURES = 200;

    public TaskRequest {
        Objects.requireNonNull(subjectId, "subjectId must not be null");
        if (subjectId.isBlank()) {
            throw new IllegalArgumentException("subjectId must not be blank");
        }
        features = features == null ? Map.of() : Map.copyOf(features);
        if (features.size() > MAX_FEATURES) {
            throw new IllegalArgumentException("too many features (max " + MAX_FEATURES + ")");
        }
        features.values().forEach(value -> {
            if (value == null || value.isNaN() || value.isInfinite()) {
                throw new IllegalArgumentException("feature values must be finite numbers");
            }
        });
    }
}
