"""Three-pass bank reconciliation: reference, amount + date, fuzzy counterparty."""

from __future__ import annotations

from dataclasses import dataclass, field
from datetime import date
from difflib import SequenceMatcher


@dataclass(frozen=True)
class Invoice:
    invoice_id: str
    customer: str
    amount: float
    due: date


@dataclass(frozen=True)
class StatementLine:
    line_id: str
    counterparty: str
    amount: float
    booked: date
    reference: str = ""


@dataclass(frozen=True)
class Match:
    invoice_id: str
    line_id: str
    rule: str
    confidence: float
    partial: bool = False


@dataclass
class ReconciliationResult:
    matches: list[Match] = field(default_factory=list)
    unmatched_invoices: list[str] = field(default_factory=list)
    unmatched_lines: list[str] = field(default_factory=list)
    exceptions: list[str] = field(default_factory=list)


def _similar(a: str, b: str) -> float:
    return SequenceMatcher(None, a.lower(), b.lower()).ratio()


def reconcile(
    invoices: list[Invoice],
    lines: list[StatementLine],
    date_window_days: int = 10,
    name_threshold: float = 0.75,
) -> ReconciliationResult:
    result = ReconciliationResult()
    open_inv = {i.invoice_id: i for i in invoices}
    open_lines = {line.line_id: line for line in lines}

    seen_refs: dict[str, str] = {}
    for line in lines:
        if line.reference and line.reference in seen_refs:
            result.exceptions.append(
                f"duplicate payment reference {line.reference} "
                f"on lines {seen_refs[line.reference]} and {line.line_id}"
            )
        seen_refs.setdefault(line.reference, line.line_id)

    def take(inv: Invoice, line: StatementLine, rule: str, confidence: float) -> None:
        partial = line.amount + 0.005 < inv.amount
        result.matches.append(
            Match(inv.invoice_id, line.line_id, rule, round(confidence, 3), partial)
        )
        if partial:
            result.exceptions.append(
                f"partial payment for {inv.invoice_id}: {line.amount:.2f} of {inv.amount:.2f}"
            )
        open_inv.pop(inv.invoice_id)
        open_lines.pop(line.line_id)

    # pass 1: exact reference
    for line in list(open_lines.values()):
        by_ref = open_inv.get(line.reference.strip().upper())
        if by_ref is not None:
            take(by_ref, line, "reference", 1.0)
    # pass 2: exact amount within the date window
    for inv in list(open_inv.values()):
        candidates = [
            ln
            for ln in open_lines.values()
            if abs(ln.amount - inv.amount) < 0.005
            and abs((ln.booked - inv.due).days) <= date_window_days
        ]
        if len(candidates) == 1:
            take(inv, candidates[0], "amount_date", 0.9)
        elif len(candidates) > 1:
            customer = inv.customer
            best = max(candidates, key=lambda ln: _similar(ln.counterparty, customer))
            take(inv, best, "amount_date_name", 0.85)
    # pass 3: fuzzy counterparty name with amount within 2% (allows fees and partials)
    for inv in list(open_inv.values()):
        scored = [
            (_similar(ln.counterparty, inv.customer), ln)
            for ln in open_lines.values()
            if ln.amount <= inv.amount * 1.02
            and abs((ln.booked - inv.due).days) <= 3 * date_window_days
        ]
        scored = [s for s in scored if s[0] >= name_threshold]
        if scored:
            score, line = max(scored, key=lambda s: s[0])
            take(inv, line, "fuzzy_name", 0.6 * score)

    result.unmatched_invoices = sorted(open_inv)
    result.unmatched_lines = sorted(open_lines)
    return result
