package com.saadshafi.enterpriseai.agenticrpa.domain.workflow;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.LongConsumer;

/**
 * Saga orchestrator with retries, idempotent replay, compensation in reverse order and a
 * maker-checker pause before money-moving steps. Not thread-safe per workflow instance.
 */
public final class SagaOrchestrator {

    public enum Status { RUNNING, AWAITING_APPROVAL, COMPLETED, COMPENSATED, FAILED }

    public record Event(Instant at, String step, String type, String detail) {
    }

    private final String workflowId;
    private final String maker;
    private final List<SagaStep> steps;
    private final WorkflowContext context;
    private final Clock clock;
    private final LongConsumer sleeper;
    private final int maxAttempts;
    private final Set<String> completed = new LinkedHashSet<>();
    private final List<Event> journal = new ArrayList<>();
    private final Set<String> approvedSteps = new LinkedHashSet<>();
    private Status status = Status.RUNNING;

    public SagaOrchestrator(String workflowId, String maker, List<SagaStep> steps, WorkflowContext context,
            Clock clock, LongConsumer sleeper, int maxAttempts) {
        this.workflowId = Objects.requireNonNull(workflowId);
        this.maker = Objects.requireNonNull(maker);
        this.steps = List.copyOf(steps);
        this.context = Objects.requireNonNull(context);
        this.clock = clock;
        this.sleeper = sleeper;
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be >= 1");
        }
        this.maxAttempts = maxAttempts;
    }

    /** Runs (or resumes) the saga until it completes, fails, or needs approval. */
    public Status run() {
        if (status == Status.COMPLETED || status == Status.COMPENSATED || status == Status.FAILED) {
            return status;
        }
        status = Status.RUNNING;
        for (SagaStep step : steps) {
            String key = context.idempotencyKey(step.name());
            if (completed.contains(key)) {
                continue; // idempotent replay: never repeat a finished step
            }
            if (step.requiresApproval() && !approvedSteps.contains(step.name())) {
                status = Status.AWAITING_APPROVAL;
                record(step.name(), "AWAITING_APPROVAL", "checker approval required");
                return status;
            }
            if (!executeWithRetry(step)) {
                compensate();
                return status;
            }
            completed.add(key);
        }
        status = Status.COMPLETED;
        record("saga", "COMPLETED", workflowId);
        return status;
    }

    /** Maker-checker: the checker must be a different person than the maker. */
    public Status approve(String checker) {
        if (status != Status.AWAITING_APPROVAL) {
            throw new IllegalStateException("nothing to approve in status " + status);
        }
        if (maker.equals(checker)) {
            throw new IllegalStateException("maker-checker violation: maker cannot approve");
        }
        SagaStep pending = steps.stream()
                .filter(s -> !completed.contains(context.idempotencyKey(s.name())))
                .findFirst().orElseThrow();
        approvedSteps.add(pending.name());
        record(pending.name(), "APPROVED", "by " + checker);
        return run();
    }

    private boolean executeWithRetry(SagaStep step) {
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            record(step.name(), "STARTED", "attempt " + attempt);
            try {
                step.execute(context);
                record(step.name(), "SUCCEEDED", "");
                return true;
            } catch (Exception e) {
                boolean retry = step.isTransient(e) && attempt < maxAttempts;
                record(step.name(), retry ? "RETRYING" : "FAILED", e.getClass().getSimpleName() + ": " + e.getMessage());
                if (!retry) {
                    return false;
                }
                sleeper.accept(100L * (1L << (attempt - 1)));
            }
        }
        return false;
    }

    private void compensate() {
        List<SagaStep> done = steps.stream().filter(s -> completed.contains(context.idempotencyKey(s.name()))).toList();
        boolean allCompensated = true;
        for (int i = done.size() - 1; i >= 0; i--) {
            SagaStep step = done.get(i);
            try {
                step.compensate(context);
                record(step.name(), "COMPENSATED", "");
            } catch (RuntimeException e) {
                allCompensated = false;
                record(step.name(), "COMPENSATION_FAILED", e.getMessage());
            }
        }
        status = allCompensated ? Status.COMPENSATED : Status.FAILED;
    }

    private void record(String step, String type, String detail) {
        journal.add(new Event(clock.instant(), step, type, detail));
    }

    public Status status() {
        return status;
    }

    public List<Event> journal() {
        return List.copyOf(journal);
    }

    public String workflowId() {
        return workflowId;
    }
}
