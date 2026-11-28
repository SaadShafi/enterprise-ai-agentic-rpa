"""Chooses the model strategy served by /v1/predict."""

from agenticrpa.adapters.strategies.baseline import BaselineStrategy
from agenticrpa.domain.ports import ModelStrategy


def build_strategy() -> ModelStrategy:
    return BaselineStrategy()
