# H converter (v2.0.0)

Native Android all-in-one **AI Video & Image Optimization Studio** (Kotlin, Jetpack Compose Material 3 Dark, Arabic RTL & English LTR, Media3 `1.5.1`, OpenGL ES 3.0 / 2.0, `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`).

## Key Features
- **Pro Image Compressor & Enhancer (`Pictures/HConverter`):**
  - Single & batch multi-select via Android Photo Picker (`PickMultipleVisualMedia`).
  - **WebP** (Lossy/Lossless), **JPEG**, **HEIF/HEIC** (API 29+ with automatic WebP fallback), and **PNG**.
  - **Smart Quality Slider (50–100%)** OR **Target Max File Size (KB)** solved automatically via binary search while preserving resolution.
  - Pre-compression visual clarity boost: Adaptive Clarity (unsharp mask), edge-preserving Light Denoise, Auto Exposure & Contrast Balance, optional **AI Photo Auto-Tune**, and EXIF orientation + GPS/camera metadata stripping.
  - **Zoomable Before/After Split Comparator** (pinch-to-zoom 1x–5x, pan, draggable divider) with live size & `% saved` readout and strict OOM safety for 50MP+ photos.
- **Pro Video Studio (`Movies/HConverter` & `Music/HConverter`):**
  - OpenGL ES 3.0 / 2.0 GPU shader engine with 6 built-in Cinematic LUT Looks + 0–100% Intensity slider + skin-tone protection.
  - Hybrid Gemini AI Colorist (`Google AI Studio (Header Auth)` via `x-goog-api-key`, editable model defaulting to `gemini-3.5-flash-lite`) with automatic local **Offline Histogram Fallback**.
  - Media3 **Trim Start/End** (`ClippingConfiguration`), **Mute Audio / Extract Audio Only (M4A/AAC)**, **Aspect Ratio Framing** (`Original`, `9:16`, `16:9`, `1:1`, `4:5`), **Live Luma Histogram Overlay + Highlight Clipping warning**, and **Extract Frame → Image Studio**.
- **Sequential Export Queue & History Tab:**
  - Queues multiple videos and batch images sequentially inside an Android 14–17 safe `dataSync` Foreground Service (with automatic `Dispatchers.Main` fallback), persistent progress notification, Cancel button, and saved export history with Open / Share / Delete actions.
- **Global Crash Catcher (Black Box):** Persists any uncaught stacktrace synchronously and offers a Copy/Clear dialog on next launch.

## Build & Verify
```bash
./gradlew test assembleDebug
```
