# MIVQO AI Android app

Native Android app targeting Android 11+ and arm64 devices such as the Realme X2 Pro (8 GB RAM / 128 GB storage).

## Build

Native builds require Android NDK 27.2 and CMake 3.22.1, installed by the CI workflow.
GitHub Actions builds a debug APK. The Android build now compiles llama.cpp from its upstream source with the Android NDK for arm64-v8a.

## Implemented
- Android 11-compatible minimum API level (28; Android 9+).
- Native Android chat shell and connectivity detection.
- Basic local chat-history persistence using SharedPreferences.
- Wi-Fi-only download manager for the Qwen2.5-1.5B-Instruct Q4_K_M GGUF model.
- Download progress and status UI; the model is stored in app-private external files storage.
- JNI bridge and native llama.cpp build configuration for loading a GGUF model and generating a short response.
- Explicit model-load action so a large model is not loaded into RAM automatically at app startup.

## Not yet implemented
- Online cloud AI endpoint and automatic online/offline routing.
- Supabase sign-in, cross-device chat/memory sync and backup.
- Real image/file understanding and voice conversation.
- Physical-device performance, thermal and memory testing on the Realme X2 Pro.

The local inference code is an initial integration and must pass the Android NDK build and then be tested on the actual phone before it is treated as ready. The model download is about 1.12 GB. Offline inference is text-only at this stage. No paid AI provider or paid fallback is configured.
