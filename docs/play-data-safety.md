# Play data-safety notes

Use these notes when filling Google Play's data-safety form. Recheck them against the final build before submission.

- App activity: questions sent to the Seraphiym server when the user asks Bryar.
- Device or other IDs: a device id is sent for daily answer limits.
- Audio: microphone audio is used only after the user taps voice capture. Speech recognition may be handled by the device/browser speech service when available; otherwise the app saves a voice note file on the device.
- Photos and videos: files the user opens are processed on the device for preview and editing.
- Files and docs: vault exports are created only when the user taps export.
- Financial info: subscriptions are handled by Google Play; the app does not collect card numbers.
- Data encryption in transit: use HTTPS for the server address in production.
- Data deletion: local vault blocks can be deleted in the app; server usage records should have a deletion path before public launch.
