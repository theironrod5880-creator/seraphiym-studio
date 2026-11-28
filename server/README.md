# Seraphiym Studio server

This small server is the piece that lets the public use Bryar without needing an API key.

How it works:

1. The app sends the question to this server.
2. This server holds the private API key in its environment.
3. The server asks the AI provider and sends the answer back.

The public never sees the key. The app never carries the key.

## Run it

Set these environment values on the server host, never in the repo:

- `AI_PROVIDER`: `gemini` or `openai`
- `AI_API_KEY`: the private key for that provider
- `AI_MODEL`: optional model name
- `PORT`: optional, defaults to `8080`
- `ACCOUNT_PLANS_JSON`: optional JSON map from device id to plan, for tester accounts. The server ignores the plan sent by the app.
- `DAILY_ANSWER_CAP`: optional global daily cap. Default `1000`.
- `MAX_MESSAGE_CHARS`: optional message length cap. Default `4000`.
- `USAGE_FILE`: optional path for durable daily usage counts. Default `./usage.json`.
- `ALLOWED_ORIGIN`: optional CORS origin. Default `*` for the phone app test build.

Then run:

```text
npm start
```

Health check:

```text
GET /health
```

Ask endpoint:

```text
POST /ask
{"message":"...","plan":"free","deviceId":"..."}
```

## Before public launch

This server now decides the plan on the server side, keeps durable daily usage counts, caps message length, applies a global daily cap, and returns generic provider errors. It is still not the final account system. Before public launch, replace tester device-plan mapping with real account checks and Play subscription verification, set a hard spending cap at the AI provider, and keep logs that do not store private user text longer than needed.
