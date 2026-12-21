# OBSIDIAN AI OpenAI backend

This Worker is a private proxy between the Android app and OpenAI. **Never put OPENAI_API_KEY in the Android app or GitHub.**

## Deploy with Cloudflare Workers

1. Create a Cloudflare account and a Worker named `obsidian-ai-api`.
2. Deploy the contents of `src/index.js` (or connect this folder to Wrangler).
3. In Worker Settings → Variables and Secrets, add:
   - Secret `OPENAI_API_KEY`: your OpenAI project API key.
   - Secret `APP_ACCESS_TOKEN`: generate a long random token used only by your OBSIDIAN app.
   - Variable `OPENAI_MODEL`: a model enabled for your API project.
4. Deploy and open `https://YOUR-WORKER.workers.dev/health`. It should return `{"ok":true,...}`.
5. In OBSIDIAN AI, open SETUP and enter the Worker URL and the APP_ACCESS_TOKEN.

OpenAI API billing is separate from ChatGPT subscriptions. Set a project budget/usage alerts before testing. Do not commit secrets to this repository.

## Endpoint

- `GET /health` — health check.
- `POST /v1/chat` — authenticated chat proxy; expects `{"messages":[{"role":"user","content":"Hello"}]}`.

The Worker uses OpenAI's Responses API and sets `store: false`. This is not a guarantee of zero data retention; review your API project's data controls and policies.

## One-tap deployment from GitHub Actions

The repository includes `.github/workflows/deploy-worker.yml`. Add these repository Actions secrets under Settings → Secrets and variables → Actions:

- `CLOUDFLARE_API_TOKEN`: Cloudflare API token with permission to edit Workers scripts.
- `CLOUDFLARE_ACCOUNT_ID`: your Cloudflare account ID.
- `OPENAI_API_KEY`: your OpenAI project API key.
- `APP_ACCESS_TOKEN`: a long random private token shared only with this app.

Then run **Actions → Deploy OBSIDIAN AI backend → Run workflow**, or push a change under `backend/cloudflare-worker/`. Never put any of these values in source files or chat. After deployment, use the Worker URL and the same APP_ACCESS_TOKEN in the Android app.
