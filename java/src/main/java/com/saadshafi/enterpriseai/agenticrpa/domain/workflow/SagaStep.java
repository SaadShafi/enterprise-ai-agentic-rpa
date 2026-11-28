package com.saadshafi.enterpriseai.agenticrpa.domain.workflow;

/** One step of a saga: an action plus the compensation that undoes it. */
public interface SagaStep {

    String name();

    /** Money-moving steps need checker approval before they run. */
    default boolean requiresApproval() {
        return false;
    }

    void execute(WorkflowContext context) throws Exception;

    void compensate(WorkflowContext context);

    /** Failures of this type are retried; anything else fails the step at once. */
    default boolean isTransient(Exception e) {
        return e instanceof TransientException;
    }

    class TransientException extends Exception {
        private static final long serialVersionUID = 1L;

        public TransientException(String message) {
            super(message);
        }
    }
}
