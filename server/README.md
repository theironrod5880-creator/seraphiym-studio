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

This starter server has daily limits by device id, but it is not the final account system. Before public launch, add real account checks, Play subscription verification, a hard spending cap at the AI provider, and logs that do not store private user text longer than needed.
