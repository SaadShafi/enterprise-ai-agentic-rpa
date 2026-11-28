# Agentic RPA for Back-Office Operations

**Project 16 of 16 in [Enterprise AI Lab](https://github.com/SaadShafi/enterprise-ai-lab)** - Agentic AI - lead language: **Java**

Durable workflows (Temporal / Camunda) with an LLM planner for reconciliation, KYC and invoice processing; maker-checker for money-moving steps.

## What you will build

**Java**

- Durable workflow engine (Temporal / Camunda 8)
- Tool execution and compensation

**Python**

- LLM planner agent that chooses steps and handles exceptions
- Browser automation for legacy screens (Playwright)

## Architecture at a glance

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

Start with the [tutorial](tutorial/01-setup.md).
