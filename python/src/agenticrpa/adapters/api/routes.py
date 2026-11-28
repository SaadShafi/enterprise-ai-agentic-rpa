"""Reconciliation and planning endpoints."""

from __future__ import annotations

from dataclasses import asdict
from datetime import date

from fastapi import APIRouter, HTTPException
from pydantic import BaseModel, ConfigDict, Field

from agenticrpa.rpa.planner import plan
from agenticrpa.rpa.reconcile import Invoice, StatementLine, reconcile


class InvoiceIn(BaseModel):
    model_config = ConfigDict(extra="forbid")

    invoice_id: str = Field(pattern=r"^[A-Za-z0-9_-]{1,40}$")
    customer: str = Field(max_length=200)
    amount: float = Field(gt=0, le=1e12)
    due: date


class LineIn(BaseModel):
    model_config = ConfigDict(extra="forbid")

    line_id: str = Field(pattern=r"^[A-Za-z0-9_-]{1,40}$")
    counterparty: str = Field(max_length=200)
    amount: float = Field(gt=0, le=1e12)
    booked: date
    reference: str = Field(default="", max_length=60)


class ReconcileIn(BaseModel):
    model_config = ConfigDict(extra="forbid")

    invoices: list[InvoiceIn] = Field(max_length=50_000)
    statement: list[LineIn] = Field(max_length=50_000)


class PlanIn(BaseModel):
    model_config = ConfigDict(extra="forbid")

    task: str = Field(min_length=5, max_length=2_000)


def build_router() -> APIRouter:
    router = APIRouter(prefix="/v1")

    @router.post("/reconcile")
    def reconcile_endpoint(body: ReconcileIn) -> dict[str, object]:
        result = reconcile(
            [Invoice(**i.model_dump()) for i in body.invoices],
            [StatementLine(**s.model_dump()) for s in body.statement],
        )
        return asdict(result)

    @router.post("/plan")
    def plan_endpoint(body: PlanIn) -> dict[str, object]:
        try:
            return asdict(plan(body.task))
        except (ValueError, LookupError) as exc:
            raise HTTPException(status_code=422, detail=str(exc)) from exc

    return router
