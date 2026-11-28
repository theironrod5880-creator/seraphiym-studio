# Seraphiym Studio

Fresh ground-up build of Seraphiym Studio.

Seraphiym Studio is a phone-first Bryar core studio. Bryar checks answers and search summaries through four tiers — love, wisdom, justice, and power — and the conscience floor, framing them in harmony with biblical principles. The studio tools help turn work into song sheets, study notes, pictures, and video plans.

## What is in this repo

- `app/` — Android app project. The app is a WebView shell around the studio page.
- `app/src/main/assets/index.html` — the studio page inside the APK.
- `index.html` — the same studio page for web preview.
- `server/` — small AI proxy server. The private API key stays on the server, never in the app.
- `docs/business-plan.md` — launch costs, subscription plan, and selling path.
- `docs/roadmap.md` — build order from foundation to public launch.

## How public AI works

The public should not need an API key. The app sends the question to Earl's server. The server holds the private key, asks the AI provider, and sends the answer back. Google Play only delivers the app; it does not run the app or the AI on Google servers.

## Build

GitHub Actions builds the debug APK after the workflow file is added at `.github/workflows/build-apk.yml`. The workflow file is delivered separately because the GitHub integration cannot add workflow files.

For Google Play, build an Android App Bundle (AAB) from the same project when the listing is ready.

## Current foundation

- Bryar bar on every page
- Offline core commands and built-in study library cards
- Voice-to-Vault capture with speech text when available and voice-note fallback
- Beat Studio with WAV export
- Song Studio with copyable song sheet and lyric reading
- Video frame export with title, picture rotate/flip/words tools
- Vaults with numbered local blocks, search, export/import, delete, and sealed-text stop
- Browser tab
- Plans and server settings; the server decides the real plan
- Android phone-status bridge, microphone permission bridge, Downloads saver, and seven-angels launcher icon

## Next build steps

1. Add the workflow file and confirm the first GitHub APK build.
2. Deploy the server with the API key set only on the server host.
3. Replace tester device-plan mapping with real accounts, Play subscription checks, and a hard AI spending cap.
4. Run the Play closed test with 12 testers for 14 days on a new personal account.
5. Build the AAB and prepare the Play listing.
