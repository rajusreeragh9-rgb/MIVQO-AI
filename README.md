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
