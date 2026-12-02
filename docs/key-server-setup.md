# Seraphiym key and server setup

Goal: Bryar answers through Earl's server. The public app never carries the API key, and the key never goes in chat, GitHub, or the APK.

## Earl's taps

1. Open Google AI Studio API keys: https://aistudio.google.com/apikey
2. Sign in with Earl's Google account.
3. Create an API key for Seraphiym.
4. Copy the key only into the server host's environment settings. Do not paste it into chat.

## Server environment values

Set these on the server host only:

- `AI_PROVIDER=gemini`
- `AI_API_KEY=` Earl's Gemini key, entered on the server host only
- `AI_MODEL=gemini-2.5-flash`
- `PORT=8080` unless the host gives another port
- `DAILY_ANSWER_CAP=1000`
- `MAX_MESSAGE_CHARS=4000`
- `ALLOWED_ORIGIN=*` for phone testing; tighten before public launch

## Run and check

Run from the `server` folder:

```text
npm start
```

Check:

```text
GET /health
```

Expected when the key is set:

```json
{"ok":true,"keySet":true}
```

Then in Seraphiym Studio, open Plans and set the server address to the HTTPS server address. The app refuses non-HTTPS server addresses except localhost testing.

## Safety rules

- Never commit `AI_API_KEY` to GitHub.
- Never put the key in the APK, `index.html`, screenshots, or chat.
- Set a provider spending cap before public use.
- Replace tester plan mapping with real accounts and Play subscription checks before public launch.
