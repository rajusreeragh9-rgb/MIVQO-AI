# MIVQO AI Android app

Native Android starter targeting the Realme X2 Pro (8 GB RAM / 128 GB storage, Android 11).

## Build a debug APK
Open this `android/` directory in Android Studio, allow Gradle sync, then run the `app` configuration on a device or emulator.

GitHub Actions also builds a debug APK and uploads it as an artifact.

## Implemented
- Native Android chat shell and automatic connectivity status.
- Basic local chat-history persistence using SharedPreferences.
- Wi-Fi-only download manager for the Qwen2.5-1.5B-Instruct Q4_K_M GGUF model.
- Download progress/status UI; the model is stored in app-private external files storage.
- The model file is downloaded from the official Qwen Hugging Face repository (approximately 1.12 GB).

## Not yet implemented
- Local GGUF inference: the downloaded file is not yet loaded by llama.cpp.
- Cloud AI endpoint and online/offline automatic AI routing.
- Supabase account sync and cross-device memory.
- Real image/file understanding and voice conversation.

The app does not fabricate AI replies while inference engines are unconfigured. The model download control is a preparation step only; a successful download does not mean offline chat is ready. The 1.5B model's speed and memory use must still be tested on the actual phone.
