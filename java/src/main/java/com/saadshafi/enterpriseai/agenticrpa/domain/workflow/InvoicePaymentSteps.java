package com.saadshafi.enterpriseai.agenticrpa.domain.workflow;

import java.util.List;

/** The invoice-payment saga: validate, reserve funds, approval, pay, notify. */
public final class InvoicePaymentSteps {

    /** Port to the core-banking system. */
    public interface PaymentGateway {
        String reserve(String account, double amount) throws Exception;

        void release(String reservationId);

        String pay(String reservationId, String beneficiaryIban) throws Exception;

        void reverse(String paymentId);
    }

    private InvoicePaymentSteps() {
    }

    public static List<SagaStep> create(PaymentGateway gateway) {
        return List.of(
                new SagaStep() {
                    public String name() {
                        return "validate_invoice";
                    }

                    public void execute(WorkflowContext c) {
                        Object amount = c.get("amount");
                        if (!(amount instanceof Number n) || n.doubleValue() <= 0) {
                            throw new IllegalArgumentException("invoice amount must be positive");
                        }
                        if (!String.valueOf(c.get("iban")).matches("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}")) {
                            throw new IllegalArgumentException("invalid beneficiary IBAN");
                        }
                    }

                    public void compensate(WorkflowContext c) {
                        // validation has no side effects
                    }
                },
                new SagaStep() {
                    public String name() {
                        return "reserve_funds";
                    }

                    public void execute(WorkflowContext c) throws Exception {
                        c.put("reservationId", gateway.reserve(String.valueOf(c.get("account")),
                                ((Number) c.get("amount")).doubleValue()));
                    }

                    public void compensate(WorkflowContext c) {
                        gateway.release(String.valueOf(c.get("reservationId")));
                    }
                },
                new SagaStep() {
                    public String name() {
                        return "execute_payment";
                    }

                    public boolean requiresApproval() {
                        return true;
                    }

                    public void execute(WorkflowContext c) throws Exception {
                        c.put("paymentId", gateway.pay(String.valueOf(c.get("reservationId")),
                                String.valueOf(c.get("iban"))));
                    }

                    public void compensate(WorkflowContext c) {
                        gateway.reverse(String.valueOf(c.get("paymentId")));
                    }
                },
                new SagaStep() {
                    public String name() {
                        return "notify_finance";
                    }

                    public void execute(WorkflowContext c) {
                        c.put("notified", Boolean.TRUE);
                    }

                    public void compensate(WorkflowContext c) {
                        c.put("notified", Boolean.FALSE);
                    }
                });
    }
}
