# Agentic RPA for Back-Office Operations

[![Java CI](https://github.com/SaadShafi/enterprise-ai-agentic-rpa/actions/workflows/java-ci.yml/badge.svg)](https://github.com/SaadShafi/enterprise-ai-agentic-rpa/actions/workflows/java-ci.yml) [![Python CI](https://github.com/SaadShafi/enterprise-ai-agentic-rpa/actions/workflows/python-ci.yml/badge.svg)](https://github.com/SaadShafi/enterprise-ai-agentic-rpa/actions/workflows/python-ci.yml) [![CodeQL](https://github.com/SaadShafi/enterprise-ai-agentic-rpa/actions/workflows/codeql.yml/badge.svg)](https://github.com/SaadShafi/enterprise-ai-agentic-rpa/actions/workflows/codeql.yml) ![License](https://img.shields.io/badge/license-Apache--2.0-blue) ![Java](https://img.shields.io/badge/Java-21-orange) ![Python](https://img.shields.io/badge/Python-3.12-blue)

> **Project 16 of 16** in [**Enterprise AI Lab**](https://github.com/SaadShafi/enterprise-ai-lab): open-source, production-grade AI in Java + Python.
> Category: **Agentic AI** - Lead language: **Java**

Durable workflows (Temporal / Camunda) with an LLM planner for reconciliation, KYC and invoice processing; maker-checker for money-moving steps.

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


## Architecture

```mermaid
flowchart LR
    client["Client / upstream system"] -->|HTTPS + OAuth2 JWT| api
    subgraph java["Java 21 - Spring Boot (hexagonal)"]
        api["REST adapter<br/>/api/v1/tasks"] --> uc["Use case<br/>TaskService"]
        uc --> policy["RiskPolicy<br/>(domain)"]
        uc --> audit["Audit adapter<br/>(masked)"]
        uc --> mlc["ML client adapter<br/>circuit breaker"]
    end
    subgraph py["Python 3.12 - FastAPI (clean architecture)"]
        ep["/v1/predict<br/>service token"] --> svc["PredictionService"] --> strat["ModelStrategy<br/>baseline, then trained model"]
    end
    mlc -->|REST, X-Service-Token| ep
```

| | Java (enterprise) | Python (AI) |
| --- | --- | --- |
| Role | Durable workflow engine (Temporal / Camunda 8)<br/>Tool execution and compensation | LLM planner agent that chooses steps and handles exceptions<br/>Browser automation for legacy screens (Playwright) |
| Framework | Spring Boot 3, Java 21 | FastAPI, Python 3.12 |
| Architecture | Hexagonal (ports and adapters), enforced by ArchUnit | Clean architecture |

**Target stack:** Temporal / Camunda 8, Spring Boot, Kafka, Playwright, Spring AI / LangGraph, PostgreSQL

**Design patterns:** Saga with compensation, Command, State, Strategy (planner), Outbox, Human-in-the-Loop

**System design:** The deterministic workflow owns the process; the agent only decides inside bounded steps; every action is idempotent and replayable.

**Big data:** Optional: Kafka for high event volume.

## Quick start

```bash
git clone https://github.com/SaadShafi/enterprise-ai-agentic-rpa.git && cd enterprise-ai-agentic-rpa

# Python model service
cd python && uv sync && uv run pytest
ML_ENVIRONMENT=dev uv run uvicorn agenticrpa.main:app --reload   # http://localhost:8000/docs

# Java enterprise service (new terminal)
cd java && ./gradlew test bootRun                                  # http://localhost:8080

# Or the whole stack
cp .env.example .env && docker compose up --build
```

## Security

Security is a prerequisite here, not an afterthought:

- OAuth2/OIDC JWT with the `ai.analyze` scope, deny-by-default authorisation
- Validation at every boundary, request size limits, no internal errors leaked
- Service-to-service token (constant-time check); the service refuses to start without secrets outside dev
- Fail-safe circuit breaker: a model outage routes cases to manual review, never auto-approves
- Masked identifiers in the audit trail; non-root, minimal container images
- CodeQL, Dependabot, dependency review and pip-audit on every change

Project focus: Credentials in a vault, injected at run time, never shown to the LLM; Maker-checker approval for money-moving steps; Full audit trail.
See the [threat model](docs/security/threat-model.md) and [SECURITY.md](SECURITY.md).

## Tutorial

A step-by-step tutorial lives in [`docs/`](docs/index.md) (MkDocs Material):
[setup](docs/tutorial/01-setup.md) - [architecture](docs/tutorial/02-architecture.md) -
[Python service](docs/tutorial/03-python-model-service.md) - [Java service](docs/tutorial/04-java-service.md) -
[security](docs/tutorial/05-security.md) - [deploy and extend](docs/tutorial/06-deploy-and-extend.md)

```bash
pip install mkdocs-material && mkdocs serve   # http://localhost:8000
```

## Repository layout

```text
java/      Spring Boot service (domain, application, adapter, config)
python/    FastAPI model service (domain, application, adapters)
docs/      Tutorial, system design, ADRs, threat model, model card, roadmap
.github/   CI (Java, Python, CodeQL, docs, dependency review), Dependabot, templates
```

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md).

## License

[Apache License 2.0](LICENSE). Built by [Muhammad Saad Shafi](https://saadshafi.com) as part of [Enterprise AI Lab](https://github.com/SaadShafi/enterprise-ai-lab).
