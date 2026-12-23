# CHROMA PRO

Native Android mobile studio for hybrid AI video color grading, OpenGL ES 3.0 GPU enhancement, smart hardware compression, and social media export.

## Architecture Highlights
- **100% Native Android:** Kotlin, Jetpack Compose (Material 3 Dark Theme), full Arabic RTL & English LTR support (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, JVM 17).
- **GPU Color Engine (Zero CPU Pixel Looping):** Custom OpenGL ES 3.0 (`#version 300 es`) fragment shader integrated with Media3 `GlEffect` / `BaseGlShaderProgram` for live 60fps ExoPlayer preview, interactive split-screen Before/After comparison, and hardware-accelerated Media3 `Transformer` export.
- **Privacy-First Hybrid AI Brain:** Extracts 1–3 downscaled keyframes (max 720p, strictly `< 100 KB` JPEG) locally via `MediaMetadataRetriever` + technical HDR/luma metadata, sends only those keyframes to `gemini-2.5-flash` with strict Structured JSON Output (`responseSchema`), and automatically falls back to the local **Offline Histogram Auto-Enhancement Engine** when offline or without an API key.
- **Smart Hardware Compression & Safe Storage:** Media3 `Transformer` presets (`Master Pro`, `TikTok/Reels/Shorts`, `YouTube HD`, `WhatsApp/Telegram`, `Custom`), hardware H.264/HEVC encoding, OpenGL HDR-to-SDR tone mapping, `EncryptedSharedPreferences` (AES-256-GCM) API key vault, and `MediaStore` (`Movies/ChromaPro`) export without ever overwriting source videos.

## Build & Verify
```bash
./gradlew testDebugUnitTest assembleDebug
```
The compiled APK is output at `app/build/outputs/apk/debug/app-debug.apk`.
