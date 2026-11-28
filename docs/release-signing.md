# Release signing

The debug APK is for testing. Google Play needs a release Android App Bundle signed with Earl's upload key.

## Rules

- Never commit a keystore or password to GitHub.
- Keep the keystore backed up in two safe places. Losing it can block updates.
- Use the same upload key for every Play update unless Google resets it.

## Build settings

The Gradle build reads these environment values when present:

- `SERAPHIYM_KEYSTORE`: path to the keystore file
- `SERAPHIYM_KEYSTORE_PASSWORD`: keystore password
- `SERAPHIYM_KEY_ALIAS`: key alias
- `SERAPHIYM_KEY_PASSWORD`: key password

When those values are set, the release build uses that signing config. When they are not set, debug builds still work for testing.

## Play step

Build the AAB, upload it in Play Console, and keep the keystore private. Muse should not receive the keystore password in chat.
