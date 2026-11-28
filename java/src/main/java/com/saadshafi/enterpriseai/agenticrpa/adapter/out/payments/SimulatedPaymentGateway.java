package com.saadshafi.enterpriseai.agenticrpa.adapter.out.payments;

import com.saadshafi.enterpriseai.agenticrpa.domain.workflow.InvoicePaymentSteps;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Simulated core-banking gateway for local runs; replace with the real adapter in production. */
@Component
public class SimulatedPaymentGateway implements InvoicePaymentSteps.PaymentGateway {

    private final Map<String, String> state = new ConcurrentHashMap<>();

    @Override
    public String reserve(String account, double amount) {
        String id = "RSV-" + UUID.randomUUID();
        state.put(id, "RESERVED");
        return id;
    }

    @Override
    public void release(String reservationId) {
        state.put(reservationId, "RELEASED");
    }

    @Override
    public String pay(String reservationId, String beneficiaryIban) {
        String id = "PAY-" + UUID.randomUUID();
        state.put(id, "PAID");
        return id;
    }

    @Override
    public void reverse(String paymentId) {
        state.put(paymentId, "REVERSED");
    }
}
