"""ASGI entry point: `uvicorn agenticrpa.main:app`."""

from agenticrpa.adapters.api.app import create_app

app = create_app()
