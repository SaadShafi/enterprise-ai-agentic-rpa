package com.saadshafi.enterpriseai.agenticrpa.domain.workflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SagaOrchestratorTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-01-15T10:00:00Z"), ZoneOffset.UTC);
    private final List<String> calls = new ArrayList<>();

    private InvoicePaymentSteps.PaymentGateway gateway(int payFailures, boolean transientFailure) {
        int[] remaining = {payFailures};
        return new InvoicePaymentSteps.PaymentGateway() {
            public String reserve(String account, double amount) {
                calls.add("reserve");
                return "R1";
            }

            public void release(String id) {
                calls.add("release:" + id);
            }

            public String pay(String id, String iban) throws Exception {
                calls.add("pay");
                if (remaining[0]-- > 0) {
                    if (transientFailure) {
                        throw new SagaStep.TransientException("timeout");
                    }
                    throw new IllegalStateException("account frozen");
                }
                return "P1";
            }

            public void reverse(String id) {
                calls.add("reverse:" + id);
            }
        };
    }

    private SagaOrchestrator saga(InvoicePaymentSteps.PaymentGateway gw) {
        var ctx = new WorkflowContext("wf1", Map.of("amount", 500.0, "account", "123456",
                "iban", "PK36SCBL0000001123456702"));
        return new SagaOrchestrator("wf1", "maker", InvoicePaymentSteps.create(gw), ctx, clock, ms -> { }, 3);
    }

    @Test
    void pausesForCheckerThenCompletes() {
        var saga = saga(gateway(0, false));
        assertThat(saga.run()).isEqualTo(SagaOrchestrator.Status.AWAITING_APPROVAL);
        assertThatThrownBy(() -> saga.approve("maker")).hasMessageContaining("maker-checker");
        assertThat(saga.approve("checker")).isEqualTo(SagaOrchestrator.Status.COMPLETED);
        assertThat(calls).containsExactly("reserve", "pay");
    }

    @Test
    void retriesTransientFailures() {
        var saga = saga(gateway(2, true));
        saga.run();
        assertThat(saga.approve("checker")).isEqualTo(SagaOrchestrator.Status.COMPLETED);
        assertThat(calls).containsExactly("reserve", "pay", "pay", "pay");
        assertThat(saga.journal()).extracting(SagaOrchestrator.Event::type).contains("RETRYING");
    }

    @Test
    void compensatesInReverseOrderOnPermanentFailure() {
        var saga = saga(gateway(1, false));
        saga.run();
        assertThat(saga.approve("checker")).isEqualTo(SagaOrchestrator.Status.COMPENSATED);
        assertThat(calls).containsExactly("reserve", "pay", "release:R1");
    }

    @Test
    void replayNeverRepeatsCompletedSteps() {
        var saga = saga(gateway(0, false));
        saga.run();
        saga.approve("checker");
        assertThat(saga.run()).isEqualTo(SagaOrchestrator.Status.COMPLETED);
        assertThat(calls).containsExactly("reserve", "pay");
    }

    @Test
    void invalidInvoiceFailsBeforeAnySideEffect() {
        var ctx = new WorkflowContext("wf2", Map.of("amount", -1.0, "account", "1", "iban", "bad"));
        var saga = new SagaOrchestrator("wf2", "maker", InvoicePaymentSteps.create(gateway(0, false)), ctx, clock,
                ms -> { }, 3);
        assertThat(saga.run()).isEqualTo(SagaOrchestrator.Status.COMPENSATED);
        assertThat(calls).isEmpty();
    }
}
