# Features and API

## What's implemented

### Java workflow engine (`domain/workflow`)
- **Saga orchestrator**: steps run in order, and on failure the completed steps are **compensated in reverse order** (for example release reserved funds, reverse a payment)
- **Retries with exponential backoff** for transient failures, with an injectable sleeper so tests stay instant
- **Idempotency**: each step has an idempotency key and a journal, so re-running or resuming a workflow never repeats a completed step (no double payments)
- **Maker-checker**: money-moving steps pause the workflow (`AWAITING_APPROVAL`) until a different, authorised user approves
- **Event journal**: every step start, success, failure, retry, compensation and approval, for audit and replay
- **Invoice-payment workflow**: validate invoice, reserve funds, approval gate, execute payment, notify. Each step has a compensation

### Python agent side (`rpa/`)
- **Bank-reconciliation matcher**: matches statement lines to invoices in three passes: exact reference, then amount + date window, then fuzzy counterparty name. Assignment is one-to-one, and the matcher detects **partial payments**, duplicates and unmatched items for the exceptions queue
- **Planner agent**: turns a natural-language back-office task into a validated plan over an **allow-listed tool catalogue**, with ordering constraints (for example `match` must come after `fetch_statement`). Plans that use unknown tools are rejected. An `LlmPlanner` slot uses an OpenAI-compatible model when configured, and its plans pass the same validation
- **Synthetic invoices and statements** for demos and tests

## API

| Method | Path | Service | Purpose |
| --- | --- | --- | --- |
| POST | `/api/v1/workflows/invoice-payment` | Java | Start an invoice-payment saga |
| POST | `/api/v1/workflows/{id}/approve` | Java | Checker approval for money-moving steps |
| GET | `/api/v1/workflows/{id}` | Java | Status and event journal |
| POST | `/v1/reconcile` | Python | Match statement lines to invoices |
| POST | `/v1/plan` | Python | Plan a back-office task over allowed tools |
