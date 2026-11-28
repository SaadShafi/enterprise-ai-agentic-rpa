"""Synthetic invoices and statement lines with realistic messiness."""

from __future__ import annotations

from datetime import date, timedelta

from agenticrpa.rpa.reconcile import Invoice, StatementLine


def sample() -> tuple[list[Invoice], list[StatementLine]]:
    d = date(2026, 1, 10)
    invoices = [
        Invoice("INV-1001", "Alpha Traders", 125_000.0, d),
        Invoice("INV-1002", "Bright Textiles Ltd", 48_500.0, d + timedelta(days=2)),
        Invoice("INV-1003", "Crescent Foods", 77_250.0, d + timedelta(days=5)),
        Invoice("INV-1004", "Delta Logistics", 30_000.0, d + timedelta(days=7)),
        Invoice("INV-1005", "Evergreen Pharma", 210_000.0, d + timedelta(days=9)),
    ]
    lines = [
        StatementLine("L1", "ALPHA TRADERS", 125_000.0, d + timedelta(days=1), "INV-1001"),
        StatementLine("L2", "Bright Textile", 48_500.0, d + timedelta(days=3)),
        StatementLine("L3", "Crescent Food Pvt", 70_000.0, d + timedelta(days=6)),
        StatementLine("L4", "Unknown Sender", 9_999.0, d + timedelta(days=4)),
        StatementLine("L5", "ALPHA TRADERS", 125_000.0, d + timedelta(days=2), "INV-1001"),
    ]
    return invoices, lines
