package com.saadshafi.enterpriseai.agenticrpa.adapter.in.web;

import com.saadshafi.enterpriseai.agenticrpa.domain.workflow.InvoicePaymentSteps;
import com.saadshafi.enterpriseai.agenticrpa.domain.workflow.SagaOrchestrator;
import com.saadshafi.enterpriseai.agenticrpa.domain.workflow.WorkflowContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Invoice-payment workflows. Maker and checker identities come from the JWT. */
@RestController
@RequestMapping("/api/v1/workflows")
public class WorkflowController {

    private final InvoicePaymentSteps.PaymentGateway gateway;
    private final Map<String, SagaOrchestrator> workflows = new ConcurrentHashMap<>();

    public WorkflowController(InvoicePaymentSteps.PaymentGateway gateway) {
        this.gateway = gateway;
    }

    @PostMapping("/invoice-payment")
    @ResponseStatus(HttpStatus.CREATED)
    public View start(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PaymentRequest body) {
        String id = UUID.randomUUID().toString();
        WorkflowContext context = new WorkflowContext(id, Map.of("invoiceId", body.invoiceId(), "amount", body.amount(),
                "account", body.account(), "iban", body.iban()));
        SagaOrchestrator saga = new SagaOrchestrator(id, jwt.getSubject(), InvoicePaymentSteps.create(gateway), context,
                Clock.systemUTC(), ms -> sleep(ms), 3);
        workflows.put(id, saga);
        saga.run();
        return View.of(saga);
    }

    @PostMapping("/{id}/approve")
    public View approve(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        SagaOrchestrator saga = find(id);
        synchronized (saga) {
            saga.approve(jwt.getSubject());
        }
        return View.of(saga);
    }

    @GetMapping("/{id}")
    public View get(@PathVariable String id) {
        return View.of(find(id));
    }

    private SagaOrchestrator find(String id) {
        SagaOrchestrator saga = workflows.get(id);
        if (saga == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "workflow not found");
        }
        return saga;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public String conflict(IllegalStateException ex) {
        return ex.getMessage();
    }

    public record PaymentRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,40}") String invoiceId,
            @Positive double amount,
            @NotBlank @Pattern(regexp = "[0-9]{6,20}") String account,
            @NotBlank @Pattern(regexp = "[A-Z]{2}\\d{2}[A-Z0-9]{11,30}") String iban) {
    }

    public record View(String id, String status, List<SagaOrchestrator.Event> journal) {
        static View of(SagaOrchestrator s) {
            return new View(s.workflowId(), s.status().name(), s.journal());
        }
    }
}
