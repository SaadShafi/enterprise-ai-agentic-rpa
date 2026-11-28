import httpx
import pytest
from fastapi.testclient import TestClient
from pydantic import SecretStr

from agenticrpa.adapters.api.app import create_app
from agenticrpa.config import Settings
from agenticrpa.rpa.planner import LlmPlanner, RulePlanner, plan, planner_from_env, validate
from agenticrpa.rpa.reconcile import reconcile
from agenticrpa.rpa.synthetic import sample

TOKEN = "w" * 40


def test_three_pass_reconciliation() -> None:
    invoices, lines = sample()
    result = reconcile(invoices, lines)
    rules = {m.invoice_id: m.rule for m in result.matches}
    assert rules["INV-1001"] == "reference"
    assert rules["INV-1002"] == "amount_date"
    assert rules["INV-1003"] == "fuzzy_name"
    assert any(m.partial for m in result.matches if m.invoice_id == "INV-1003")
    assert result.unmatched_invoices == ["INV-1004", "INV-1005"]
    assert result.unmatched_lines == ["L4", "L5"]
    assert any("duplicate payment reference" in e for e in result.exceptions)
    assert any("partial payment" in e for e in result.exceptions)


def test_planner_validation() -> None:
    p = plan("Please reconcile the January bank statement", RulePlanner())
    assert p.steps[0] == "fetch_statement" and not p.needs_approval
    assert plan("Run the vendor payment batch", RulePlanner()).needs_approval
    with pytest.raises(ValueError, match="not allowed"):
        validate("x", ["fetch_statement", "delete_database"])
    with pytest.raises(ValueError, match="requires"):
        validate("x", ["match"])
    with pytest.raises(ValueError):
        validate("x", [])
    with pytest.raises(LookupError):
        RulePlanner().propose("make coffee")


def test_llm_planner_output_is_validated(monkeypatch: pytest.MonkeyPatch) -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        content = 'Plan: ["fetch_statement", "fetch_invoices", "match", "notify"]'
        return httpx.Response(200, json={"choices": [{"message": {"content": content}}]})

    client = httpx.Client(base_url="http://llm", transport=httpx.MockTransport(handler))
    p = plan("reconcile", LlmPlanner("http://llm", "m", client=client))
    assert p.steps[-1] == "notify"
    monkeypatch.delenv("ML_LLM_BASE_URL", raising=False)
    assert isinstance(planner_from_env(), RulePlanner)
    monkeypatch.setenv("ML_LLM_BASE_URL", "http://localhost:9")
    assert isinstance(planner_from_env(), LlmPlanner)


def test_api(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.delenv("ML_LLM_BASE_URL", raising=False)
    client = TestClient(create_app(Settings(environment="test", service_token=SecretStr(TOKEN))))
    h = {"X-Service-Token": TOKEN}
    body = {
        "invoices": [
            {"invoice_id": "INV-1", "customer": "Alpha", "amount": 10.0, "due": "2026-01-10"}
        ],
        "statement": [
            {
                "line_id": "L1",
                "counterparty": "Alpha",
                "amount": 10.0,
                "booked": "2026-01-11",
                "reference": "INV-1",
            }
        ],
    }
    assert (
        client.post("/v1/reconcile", json=body, headers=h).json()["matches"][0]["rule"]
        == "reference"
    )
    assert (
        client.post("/v1/plan", json={"task": "reconcile statement"}, headers=h).status_code == 200
    )
    assert client.post("/v1/plan", json={"task": "make me coffee"}, headers=h).status_code == 422
