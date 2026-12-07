# AI Hub Gateway

Private-key proxy for the Android AI Hub app. The OpenRouter key is stored only as a hosting-provider secret and is never shipped in the APK.

## Deploy on Render (free tier)

1. Push this repository to GitHub.
2. In Render, choose **New → Blueprint** and connect this repository.
3. Render reads `render.yaml` and creates the `free-ai-hub-gateway` web service.
4. In the service's **Environment** settings, add `OPENROUTER_API_KEY` as a secret. Create the key in your own OpenRouter account; do not paste it into GitHub.
5. Deploy. Open `https://YOUR-SERVICE.onrender.com/health`. It should return `ok: true` and `configured: true`.
6. Copy the service URL into the Android app's **Server address** setting.

The free Render service may sleep when idle and cold-start slowly. Free OpenRouter models have provider quotas and may be unavailable. A shared server key can incur usage/limits on the owner's OpenRouter account.

## API

- `GET /health`
- `GET /api/models` — up to 20 currently listed free text models, including Auto Free.
- `GET /api/models/availability?model_id=...`
- `POST /api/chat/completions` — only accepts models from the free catalogue.

The gateway applies a basic in-memory per-IP rate limit (12 requests/minute), restricts the model list to free text models, and caps output tokens. This is a starter deployment, not production-grade abuse protection. Add stronger authentication and persistent rate limiting before sharing widely.

## Local development

```bash
cd backend
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
export OPENROUTER_API_KEY="your-key"
uvicorn main:app --reload
```
