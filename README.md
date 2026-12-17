# wac-media-helper

Android helper app (prototype) that uploads minimized WhatsApp media
(WebP thumbnails / video posters) to a self-hosted wac archive using
hash-first dedupe and resumable tus uploads, with a light background
queue (WorkManager) and full Watched/Uploaded transparency.

Status: **prototype, build not yet verified** — not published, not production.
Plan reviewed to 92/100; server foundation phase 1 (tus endpoint,
check-hashes, matching review) is live in the wac server. Android update
code (TusClient, HashFirst, Minimize, UploadWorker, WatchedScreen) is in
this repo but has not been build-verified yet (no Android SDK in the
build VM; needs Android Studio/AI Studio build + on-device test).
See `docs/ANDROID-UPDATE.md`.

## Design summary
- No bulk zip. Originals stay on the phone; minimized versions upload.
- Hash-first: SHA-256 check before transfer, dedupe by hash.
- tus resumable upload, 4 MiB chunks, resume after kill/reboot.
- One item at a time, streaming, Wi-Fi/charging/thermal constraints.
- Watched/Uploaded screens: every file visible with per-file status,
  pause/resume/skip. No silent uploads.
- Strict matching: filename alone never auto-links; ambiguous -> review.

See `docs/PLAN.md` (Bahasa Indonesia) and `docs/BRIEF.md`.

## Configuration
Base URL and helper token are entered in app settings (encrypted storage).
Never hardcode tokens. Example base URL: `https://example.com`.

## License
MIT
