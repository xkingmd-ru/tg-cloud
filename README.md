# TG Cloud — Telegram as personal cloud storage

Kotlin + Jetpack Compose (Material 3), MVVM (ViewModel + StateFlow, unidirectional data flow),
Room, WorkManager foreground workers, TDLib (official Telegram API). Android 11+ (minSdk 30).

## Setup (one-time)

1. **TDLib**: already wired via Maven Central — `io.github.tdlib-android:core:0.1.4`
   (TDLib **1.8.71**, `org.drinkless.tdlib` bindings + `libtdjni.so` for 4 ABIs).
   It is built from official `tdlib/td` source through public GitHub Actions
   (https://github.com/AkashPriyadarshii/tdlib-android) and published signed to Maven Central.
   Prefer zero third-party trust? Use the **"Build APK (TDLib from source)"** workflow —
   it compiles TDLib v1.8.71 from `tdlib/td` directly in your own CI.
2. **Gradle wrapper**: `gradle wrapper --gradle-version 8.4` (or just open in Android Studio).
3. **API credentials**: get `API_ID`/`API_HASH` at https://my.telegram.org.
   They are **not** hard-coded and **not** in gradle.properties — you enter them on the
   Login/Settings screen; they are stored in `EncryptedSharedPreferences` (Android Keystore,
   AES256-GCM). The TDLib session DB is encrypted with a random key kept in the same store.

## Get the APK without any local setup (easiest)

1. Push this `tgcloud/` folder to a GitHub repo.
2. GitHub → **Actions** tab → "Build APK" runs automatically (~5–8 min).
3. Download **TG-Cloud-debug-apk** from the run's Artifacts, unzip, install
   `app-debug.apk` on your phone (Android 11+). Allow "install unknown apps".

The workflow never embeds secrets — enter API_ID/API_HASH on first launch.

## Build / run

```
./gradlew installDebug          # device on Android 11+
./gradlew testDebugUnitTest     # ViewModel reducers, limits, Room search (Robolectric)
./gradlew connectedDebugAndroidTest  # Compose UI flow tests
```

## Features

- **Login**: phone → SMS code → 2FA password (MTProto via TDLib), or **QR**:
  TDLib calls `auth.exportLoginToken` and surfaces the `tg://login` link (rendered as QR);
  your already-logged-in phone scans it and calls `auth.acceptLoginToken` — this device
  becomes authorized automatically. Session persists across restarts.
- **Upload**: system file picker → unique WorkManager foreground job (`enqueueUniqueWork`,
  no duplicates) → TDLib `sendMessage(InputFileLocal)` to **Saved Messages** (peer = self).
  TDLib internally splits files into 512 KB parts via `upload.saveBigFilePart`.
  Progress shown in-app (dialog) and in the notification. Limits enforced: **2 GB free /
  4 GB Premium** (checked against `user.is_premium`, re-checked in the worker).
  `FLOOD_WAIT_X` / `FLOOD_PREMIUM_WAIT_X` → wait the server-suggested time, then retry;
  other failures retry with exponential backoff (up to 5 attempts). Transfers survive app close.
- **Download**: detail screen → foreground worker → TDLib `downloadFile` with progress →
  copy saved to public **Downloads** (MediaStore).
- **Local index**: Room stores message ID, TDLib file ID, name, size, date, tags, description.
  Search over names/tags; **tags act as folders** (editable in detail view); sort by date/name/size.
- **Sharing**: *Forward* picks a chat (`getChats`) and uses `forwardMessages(sendCopy=true)` —
  original stays in Saved Messages. *Share* downloads first if needed, then fires the Android
  share sheet via `FileProvider`.
- **Delete**: revokes the message in Saved Messages and removes the local row.
- **Settings**: account info (name/phone/Premium), update API credentials, logout
  (TDLib destroys its session DB; local index cleared).

## Architecture

```
ui/        Compose screens (stateless) + routes wiring ViewModels
vm/        LoginVm, FilesVm, DetailVm, SettingsVm — StateFlow UI state, pure reducers
data/      Room: FileEntity / FileDao / AppDb + FileRepo interface
work/      UploadWorker, DownloadWorker (CoroutineWorker, setForeground, retry)
core/      Tg (TDLib coroutine wrapper), SecureStore, Limits
```

UI state flows ViewModel → Compose; events flow Compose → ViewModel. No user data is logged.

## Notes

- Permissions: INTERNET, FOREGROUND_SERVICE(_DATA_SYNC), POST_NOTIFICATIONS.
- Only official APIs are used; no limit bypasses, no hard-coded keys.
- Code targets TDLib **1.8.71** (field-style construction, verified against the published AAR).
