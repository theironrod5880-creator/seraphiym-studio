# Seraphiym Studio

Fresh ground-up build of Seraphiym Studio.

Seraphiym Studio is a phone-first creator ledger and study companion. The unique service is the voice-to-vault creator ledger: speak, write, sing, or paste the work; Bryar files it as a numbered block; then the studio tools help turn it into a song sheet, study note, picture, or video plan.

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
- Offline core commands
- Beat Studio foundation
- Song Studio with copyable song sheet
- Video and picture preview tools
- Vaults with numbered local blocks and sealed-text stop
- Browser tab
- Plans and server settings
- Android phone-status bridge and Downloads saver

## Next build steps

1. Add the workflow file and confirm the first GitHub APK build.
2. Deploy the server with the API key set only on the server host.
3. Add real accounts, Play subscription checks, and a hard AI spending cap.
4. Run the Play closed test with 12 testers for 14 days on a new personal account.
5. Build the AAB and prepare the Play listing.
