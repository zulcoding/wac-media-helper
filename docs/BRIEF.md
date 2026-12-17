AI Studio Android prototype brief — wac media reference download/upload.
Rizky approved prototype now 2026-12-17 12:56 WIB, on existing wac endpoints.

App: Android (Kotlin/Compose preferred), sideload APK for Rizky's phone.
Backend: https://example.com (your wac server) (auth-protected; helper token to be issued
separately, never hardcode credentials; base URL + token entered in app settings,
stored in EncryptedSharedPreferences).

Features prototype:
1. Settings: base URL, helper token, test connection.
2. Requests inbox: list pending media requests from wac (group/date/sender/type),
   tap request -> pick file (SAF picker) or find in WhatsApp Media folder ->
   upload to wac attach endpoint, show status pending->fulfilled.
3. WhatsApp Media folder: one-time SAF grant to
   Android/media/com.whatsapp/WhatsApp/Media/, background WorkManager scan
   (Wi-Fi/charging constraints configurable), match filename date + timestamp +
   sender + type, ambiguous -> confirmation list in app, never auto-attach ambiguous.
4. Media reference browse/download: list stored media per group from wac,
   thumbnail/preview, download to gallery, copy stable reference link/ID.
5. Status sync both ways, offline queue with retry, clear error states.

Constraints: no root, no WhatsApp DB access, no credential hardcoding,
least-privilege permissions, Indonesian UI labels.
Deliverable: complete Android Studio project code + build instructions;
note any endpoint gaps vs existing wac API instead of inventing server behavior.
