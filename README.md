# JARVIS — Private Personal Assistant

JARVIS is a Malayalam-first, website-only personal assistant. It runs in the browser using code included in this repository.

## AI and privacy approach

- No ChatGPT, Gemini, external AI model, API key, or remote inference service is used.
- Conversation processing is performed by the local TypeScript logic in the website.
- Profile details, memories, reminders, and chat history are stored in the browser.
- The conversational engine uses language normalization, conversation history, saved context, intent handling, and deterministic reasoning rules.
- It does not send chat messages to an external AI provider.

## Current capabilities

- Malayalam, Manglish, and English input handling for supported patterns.
- Personal profile and memory storage.
- Context-aware replies that can use earlier statements and saved plans.
- Planner reminders and Money Manager calculations.
- Basic arithmetic and selected personal-assistant tasks.

## Important limitations

JARVIS is a hand-written local reasoning system, not a trained large language model. It can combine information it has been given and apply implemented rules, but it cannot reliably answer every open-ended question or independently learn all facts about the world. When it is unsure, it should ask for clarification instead of inventing an answer.

## Run locally

1. Install Node.js 20 or later.
2. Run `npm install`.
3. Run `npm run dev` to start the website locally.
4. Run `npm run build` to type-check and build the production website.

## Data

The website stores personal data in browser storage on the current device/browser. Clearing browser data can remove it. Use the built-in backup option in Profile & Memory to export a copy.
