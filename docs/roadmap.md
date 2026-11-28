# Next steps: Agentic RPA for Back-Office Operations

The core of this project is implemented and tested (see [Features and API](features.md)).
These are the production upgrades planned next:

- [ ] Train on the full public dataset (Synthetic invoices and bank statements) and publish metrics in the model card
- [ ] Target architecture at scale: The deterministic workflow owns the process; the agent only decides inside bounded steps; every action is idempotent and replayable.
- [ ] Observability: OpenTelemetry traces, Grafana dashboards, load-test results
- [ ] Hardening: rate limiting, signed model artifacts, SBOM and signed releases
- [ ] Demo video and a hosted live demo

## Target stack

- Temporal / Camunda 8
- Spring Boot
- Kafka
- Playwright
- Spring AI / LangGraph
- PostgreSQL
