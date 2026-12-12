# MIVQO AI

A private, Malayalam-first personal AI assistant PWA. This repository is independent from the MIVQO shopping business.

## Android online + offline roadmap
The target is one Android app that uses a cloud model while online and a local GGUF model when offline. The device target is Realme X2 Pro (8 GB RAM / 128 GB). See [the Android/offline architecture plan](docs/ANDROID_OFFLINE_PLAN.md). The current PWA is only an early web foundation; it does not yet run a local AI model or provide offline AI inference.

## Current foundation
- React + TypeScript + Vite
- Supabase Auth, Postgres, private Storage
- Row Level Security on all personal tables
- Responsive chat shell and browser speech input/output
- PWA manifest and basic offline app-shell caching
- No paid API is called by the starter app

## Local setup
1. Install Node.js 20+.
2. Copy `.env.example` to `.env.local`.
3. Add the Supabase project URL and publishable key from your separate Supabase project.
4. Run `npm install` then `npm run dev`.

## AI provider status
AI generation is intentionally disabled until a provider and its free-tier privacy/limits are explicitly selected. Never place provider secrets in browser code or GitHub. Store them only as Supabase Edge Function secrets. The free Gemini API tier currently states that submitted content may be used to improve Google products; do not send sensitive personal data through that tier without accepting that trade-off.

## Supabase
The initial schema is in `supabase/migrations/202612120001_initial_personal_ai_schema.sql`. It has already been applied to the dedicated project. All personal tables and the `personal-files` bucket are private and owner-scoped.

## Zero-cost limits
Supabase Free currently includes 500 MB database, 1 GB file storage, 5 GB egress, and 500,000 Edge Function invocations; inactive free projects may pause after about a week. Quotas and provider policies can change. The app must stop rather than switch to paid usage when a free quota is exhausted.


## Online AI setup (free-tier only)

The web app calls the Supabase Edge Function `mivqo-chat`. The Gemini API key is intentionally kept on the Supabase server and must never be placed in Vite variables, Android source, or the public repository.

1. Create a Gemini API key in Google AI Studio: https://aistudio.google.com/app/apikey
2. In Supabase Dashboard, open Project Settings / Edge Functions / Secrets (or Edge Functions / Secrets).
3. Add a secret named `GEMINI_API_KEY` and paste the key there. Do not commit the key or send it in chat.
4. Keep the Google AI API project on the free tier. Do not enable paid billing for this MIVQO AI integration.
5. Sign in to MIVQO AI and test a short Malayalam message.

The Edge Function uses `gemini-3.8-flash`, requires a valid Supabase Auth JWT, and returns a clear error if the free quota is unavailable. It does not switch to a paid provider. Google's free-tier data-use terms should be reviewed before sending private or sensitive content.

Important limitations: Android local inference still requires testing on the actual Realme X2 Pro. Uploaded documents/images are stored privately but are not yet parsed by the AI. Browser speech input/output depends on browser and device support. No online-to-offline automatic routing or Supabase history sync in the native Android app is complete yet.
