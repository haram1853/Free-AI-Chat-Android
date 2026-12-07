import os
import time
from collections import defaultdict, deque
from typing import Any

import httpx
from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

OPENROUTER_API_KEY = os.getenv("OPENROUTER_API_KEY", "").strip()
OPENROUTER_BASE = "https://openrouter.ai/api/v1"
MAX_MODELS = 20
MAX_TEAM_SIZE = 5
MAX_MESSAGE_CHARS = 6000
MAX_OUTPUT_TOKENS = 700
RATE_LIMIT_REQUESTS = 12
RATE_LIMIT_WINDOW = 60

app = FastAPI(title="AI Hub Gateway", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["GET", "POST"],
    allow_headers=["Content-Type"],
)

_http = httpx.AsyncClient(timeout=httpx.Timeout(75.0, connect=12.0))
_rate: dict[str, deque[float]] = defaultdict(deque)
_catalog_cache: tuple[float, list[dict[str, Any]]] = (0.0, [])


class ChatMessage(BaseModel):
    role: str = Field(pattern="^(user|assistant|system)$")
    content: str = Field(min_length=1, max_length=MAX_MESSAGE_CHARS)


class ChatRequest(BaseModel):
    model: str = Field(min_length=1, max_length=200)
    messages: list[ChatMessage] = Field(min_length=1, max_length=24)
    temperature: float = Field(default=0.7, ge=0.0, le=1.5)


def require_server_key() -> str:
    if not OPENROUTER_API_KEY:
        raise HTTPException(status_code=503, detail="Сервер ещё не настроен: добавьте OPENROUTER_API_KEY в секреты хостинга.")
    return OPENROUTER_API_KEY


def apply_rate_limit(request: Request) -> None:
    # Basic per-IP protection for a public demo gateway. Use a stronger shared
    # authentication/rate-limit service before opening this to a large audience.
    host = request.client.host if request.client else "unknown"
    now = time.monotonic()
    bucket = _rate[host]
    while bucket and now - bucket[0] > RATE_LIMIT_WINDOW:
        bucket.popleft()
    if len(bucket) >= RATE_LIMIT_REQUESTS:
        raise HTTPException(status_code=429, detail="Слишком много запросов. Подожди минуту.")
    bucket.append(now)


async def openrouter_headers() -> dict[str, str]:
    return {
        "Authorization": f"Bearer {require_server_key()}",
        "Content-Type": "application/json",
        "HTTP-Referer": "https://github.com/haram1853/Free-AI-Chat-Android",
        "X-Title": "Free AI Hub",
    }


async def free_catalog() -> list[dict[str, Any]]:
    global _catalog_cache
    cached_at, cached = _catalog_cache
    if cached and time.monotonic() - cached_at < 300:
        return cached
    response = await _http.get(
        f"{OPENROUTER_BASE}/models",
        headers=await openrouter_headers(),
    )
    if response.status_code != 200:
        raise HTTPException(status_code=502, detail="Не удалось получить каталог моделей OpenRouter.")
    raw = response.json().get("data", [])
    result: list[dict[str, Any]] = [{
        "id": "openrouter/free",
        "name": "Auto Free",
        "description": "Автоматический выбор бесплатной модели OpenRouter",
    }]
    seen = {"openrouter/free"}
    for item in raw:
        model_id = str(item.get("id", ""))
        pricing = item.get("pricing") or {}
        architecture = item.get("architecture") or {}
        modalities = architecture.get("output_modalities") or ["text"]
        try:
            is_free = float(pricing.get("prompt", 1)) == 0.0 and float(pricing.get("completion", 1)) == 0.0
        except (TypeError, ValueError):
            is_free = False
        if not model_id or model_id in seen or not is_free or "text" not in modalities:
            continue
        if any(tag in model_id.lower() for tag in ("embed", "moderation", "whisper", "tts", "image")):
            continue
        result.append({
            "id": model_id,
            "name": str(item.get("name") or model_id),
            "description": "Бесплатная текстовая модель OpenRouter",
        })
        seen.add(model_id)
        if len(result) >= MAX_MODELS:
            break
    _catalog_cache = (time.monotonic(), result)
    return result


@app.get("/health")
async def health():
    return {"ok": True, "configured": bool(OPENROUTER_API_KEY), "service": "AI Hub Gateway"}


@app.get("/api/models")
async def models(request: Request):
    apply_rate_limit(request)
    return {"data": await free_catalog()}


@app.get("/api/models/availability")
async def model_availability(request: Request, model_id: str):
    apply_rate_limit(request)
    if model_id == "openrouter/free":
        return {"available": True, "detail": "Auto Free router"}
    catalog_ids = {item["id"] for item in await free_catalog()}
    if model_id not in catalog_ids:
        raise HTTPException(status_code=404, detail="Модель не найдена в бесплатном каталоге.")
    response = await _http.get(
        f"{OPENROUTER_BASE}/models/{model_id}/endpoints",
        headers=await openrouter_headers(),
    )
    if response.status_code != 200:
        return {"available": False, "detail": "OpenRouter сейчас не показывает активный endpoint."}
    endpoints = (response.json().get("data") or {}).get("endpoints") or []
    return {"available": len(endpoints) > 0, "detail": "Провайдер найден" if endpoints else "Нет активного провайдера"}


@app.post("/api/chat/completions")
async def chat(body: ChatRequest, request: Request):
    apply_rate_limit(request)
    catalog_ids = {item["id"] for item in await free_catalog()}
    if body.model not in catalog_ids:
        raise HTTPException(status_code=400, detail="Разрешены только модели из бесплатного каталога AI Hub.")
    payload = {
        "model": body.model,
        "messages": [message.model_dump() for message in body.messages],
        "temperature": body.temperature,
        "max_tokens": MAX_OUTPUT_TOKENS,
    }
    response = await _http.post(
        f"{OPENROUTER_BASE}/chat/completions",
        headers=await openrouter_headers(),
        json=payload,
    )
    if response.status_code != 200:
        try:
            detail = response.json().get("error", {}).get("message", "Ошибка провайдера модели.")
        except Exception:
            detail = "Ошибка провайдера модели."
        raise HTTPException(status_code=response.status_code if response.status_code < 500 else 502, detail=str(detail)[:400])
    return response.json()
