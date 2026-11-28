"""Planner agent: natural-language task -> validated plan over allow-listed tools."""

from __future__ import annotations

import json
import os
import re
from dataclasses import dataclass
from typing import Protocol

import httpx

TOOLS: dict[str, str] = {
    "fetch_statement": "Download the bank statement for the period",
    "fetch_invoices": "Load open invoices from the ERP",
    "match": "Reconcile statement lines with invoices",
    "create_exception_case": "Open cases for unmatched or partial items",
    "prepare_payment": "Prepare a payment batch (requires checker approval)",
    "notify": "Notify the finance team with a summary",
    "kyc_check": "Run KYC screening on a customer",
}
REQUIRES = {
    "match": {"fetch_statement", "fetch_invoices"},
    "create_exception_case": {"match"},
    "prepare_payment": {"match"},
}
INTENTS: list[tuple[tuple[str, ...], list[str]]] = [
    (
        ("reconcil", "match payments", "bank statement"),
        ["fetch_statement", "fetch_invoices", "match", "create_exception_case", "notify"],
    ),
    (
        ("pay", "vendor payment", "payment run"),
        ["fetch_statement", "fetch_invoices", "match", "prepare_payment", "notify"],
    ),
    (("kyc", "onboard", "screen"), ["kyc_check", "notify"]),
]


@dataclass(frozen=True)
class Plan:
    task: str
    steps: tuple[str, ...]
    needs_approval: bool


def validate(task: str, steps: list[str]) -> Plan:
    if not steps:
        raise ValueError("empty plan")
    unknown = [s for s in steps if s not in TOOLS]
    if unknown:
        raise ValueError(f"plan uses tools that are not allowed: {unknown}")
    done: set[str] = set()
    for step in steps:
        missing = REQUIRES.get(step, set()) - done
        if missing:
            raise ValueError(f"step '{step}' requires {sorted(missing)} first")
        done.add(step)
    return Plan(task, tuple(steps), needs_approval="prepare_payment" in steps)


class PlannerPort(Protocol):
    def propose(self, task: str) -> list[str]: ...


class RulePlanner:
    def propose(self, task: str) -> list[str]:
        lowered = task.lower()
        for cues, steps in INTENTS:
            if any(c in lowered for c in cues):
                return list(steps)
        raise LookupError("task not understood; configure an LLM planner or rephrase")


class LlmPlanner:
    def __init__(
        self, base_url: str, model: str, api_key: str = "", client: httpx.Client | None = None
    ) -> None:
        self._client = client or httpx.Client(base_url=base_url, timeout=30)
        self._model = model
        self._headers = {"Authorization": f"Bearer {api_key}"} if api_key else {}

    def propose(self, task: str) -> list[str]:
        catalogue = "\n".join(f"- {k}: {v}" for k, v in TOOLS.items())
        response = self._client.post(
            "/v1/chat/completions",
            headers=self._headers,
            json={
                "model": self._model,
                "temperature": 0,
                "messages": [
                    {
                        "role": "system",
                        "content": f"Plan with these tools only:\n{catalogue}\n"
                        "Reply with a JSON array of tool names.",
                    },
                    {"role": "user", "content": task},
                ],
            },
        )
        response.raise_for_status()
        content = str(response.json()["choices"][0]["message"]["content"])
        match = re.search(r"\[.*\]", content, re.DOTALL)
        steps = json.loads(match.group(0)) if match else []
        return [str(s) for s in steps]


def planner_from_env() -> PlannerPort:
    url = os.environ.get("ML_LLM_BASE_URL")
    if url:
        return LlmPlanner(
            url, os.environ.get("ML_LLM_MODEL", "local-model"), os.environ.get("ML_LLM_API_KEY", "")
        )
    return RulePlanner()


def plan(task: str, planner: PlannerPort | None = None) -> Plan:
    return validate(task, (planner or planner_from_env()).propose(task))
