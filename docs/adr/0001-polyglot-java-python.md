# ADR 0001: Java for the enterprise service, Python for models

**Status:** Accepted

## Context

Agentic RPA for Back-Office Operations needs both state-of-the-art ML tooling and enterprise-grade integration,
security and operability.

## Decision

Python owns training, evaluation and inference (LLM planner agent that chooses steps and handles exceptions, Browser automation for legacy screens (Playwright)).
Java owns the public API, security, workflows and integration (Durable workflow engine (Temporal / Camunda 8), Tool execution and compensation).
They communicate over a versioned HTTP contract (`POST /v1/predict`) and, where
streaming is needed, Kafka events with a schema registry. Lead language for this project:
**Java**.

## Consequences

- Each side uses its strongest ecosystem; no logic is written twice.
- The contract must be versioned and tested on both sides.
- Two build toolchains in CI (Gradle and uv).
