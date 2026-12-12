# MIVQO AI Android app

Native Android starter for the Realme X2 Pro target (8 GB RAM / 128 GB storage).

## Build a debug APK
Open this `android/` directory in Android Studio (Hedgehog or newer), allow Gradle sync, then run the `app` configuration on a device or emulator.

A GitHub Actions workflow also builds a debug APK and uploads it as an artifact.

## Current honest status
- Native Android app shell and automatic connectivity status: implemented.
- Basic local chat-history persistence: implemented using SharedPreferences.
- Cloud AI endpoint: not connected.
- Local GGUF/llama.cpp inference: not connected.
- Model download, offline generation, Supabase sync, image/file understanding and voice: future work.

The app deliberately does not pretend to generate AI responses while either engine is unconfigured.
