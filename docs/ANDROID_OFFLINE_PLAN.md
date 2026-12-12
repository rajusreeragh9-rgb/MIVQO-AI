# MIVQO AI — Android Online + Offline Plan

## Target device
- Realme X2 Pro
- Snapdragon 855+
- 8 GB RAM, 128 GB storage
- Android 11 (as previously reported)

## Product requirement
One Android app with one chat interface and two inference backends:
1. Online backend: a cloud model through a secured server-side endpoint. Provider secrets must never be embedded in the APK or browser bundle.
2. Offline backend: a quantized GGUF model stored on device and executed locally. No network call is required for local text generation.

The app should select the online backend when connectivity and the configured free service are available, and fall back to the local model when offline or when the online service is unavailable. It must never silently switch to a paid service.

## Offline model starting point
Evaluate Qwen2.5-1.5B-Instruct GGUF, Q4_K_M (about 1.12 GB in the official Qwen repository). This is a starting candidate, not a guarantee of performance on this handset. Test generation speed, heat, battery use, Malayalam quality, and memory pressure on the actual device before locking the model. Keep model download optional and let the user delete it to reclaim storage.

Model source: https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF

## Android runtime
Use llama.cpp's Android binding / native inference engine for GGUF. Keep inference behind a small app interface (loadModel, unloadModel, generate, cancel, modelStatus) so the chat UI does not depend on one model runtime.

Reference: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md

## Data and sync
- Keep local chat history and user-approved memories in an on-device database so they remain available offline.
- When signed in and online, sync eligible records with the existing Supabase project.
- Use stable IDs and timestamps; resolve conflicts without deleting newer local messages.
- Attachments remain on-device until the user explicitly chooses cloud backup.
- Do not send personal memories or files to a cloud model unless the user knowingly enables that behavior.

## Feature boundaries
Offline first milestone:
- Text chat with the local model
- Local chat history and explicit memory controls
- Basic device speech input/output where Android language support exists

Online-only features:
- Web search and current information
- Cloud model responses
- Cloud image generation

Image understanding and document analysis offline are later milestones and require compatible local vision/document models; they are not implied by the text model.

## Build stages
1. Preserve the existing React/Vite PWA as the current UI prototype.
2. Add a native Android shell and the llama.cpp Android runtime.
3. Download and load the model on demand; never bundle a 1+ GB model in the APK.
4. Add local database storage and sync with Supabase.
5. Add the online model endpoint with free-quota limits and hard stop on quota exhaustion.
6. Build and test a signed debug APK on the Realme X2 Pro, including airplane-mode tests.

## Honest status
The current repository is a web/PWA foundation. It does not yet contain a native Android project, a local inference runtime, or a connected online AI model. A successful website deployment does not mean the Android/offline AI features are already implemented.
