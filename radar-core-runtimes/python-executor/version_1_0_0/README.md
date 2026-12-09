# Python executor runtime

Runs a zip of Python test files in a temporary directory and returns JSON:

```http
POST /execute?entrypoint=main.py
Content-Type: application/zip
```

The runtime exposes `GET /health` and listens on port `8000`.
