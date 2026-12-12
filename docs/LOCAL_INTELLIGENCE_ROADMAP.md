# JARVIS local intelligence roadmap

## Product decision
The first release is chat-only. Voice input, speech output, microphone controls, and listen buttons are out of scope until the chat intelligence is useful and reliable.

The current user requirement is strict: no downloaded model, no external AI API, and use our own code as far as possible.

## Honest capability boundary
A deterministic JavaScript program can parse known language patterns, retrieve stored facts, perform calculations, reason over explicit rules, plan tasks, and call application features. It cannot acquire general human-like language understanding or open-ended reasoning merely by storing more examples. Adding more rules does not turn it into a trained language model. JARVIS must say when it does not know rather than invent an answer.

## Intelligence architecture (incremental)
1. **Conversation context** — retain recent turns, detect follow-up references, and summarize older turns into compact context.
2. **Language normalization** — normalize Malayalam script, Manglish spelling variants, English, punctuation, and common typos without destroying the original message.
3. **Intent and entity extraction** — identify requests, questions, dates, times, amounts, people, tasks, preferences, and corrections.
4. **Personal memory** — store explicit facts with source, timestamp, confidence, and user correction history. Ask before storing sensitive or ambiguous details. Support edit, forget, export, and backup.
5. **Reasoning layer** — use transparent rules, arithmetic, date/time calculations, constraints, and multi-step task planning. Keep intermediate steps inspectable.
6. **Action layer** — create reminders, update the planner, record income/expenses/debts, and confirm before consequential actions.
7. **Evaluation and learning loop** — maintain a test set of real Malayalam/Manglish questions, record failed intents, let the user correct answers, add reviewed parser/rule improvements, and rerun regression tests. User conversations must not silently rewrite executable code.
8. **Knowledge base** — allow user-provided notes/documents and curated offline reference data to be indexed locally. This is retrieval, not general world knowledge.

## Privacy and storage
The current local prototype stores data in browser localStorage. That is not durable across browser-data clearing, device changes, or all browser contexts. Before relying on JARVIS for daily tasks, migrate personal records and conversation history to the existing authenticated, owner-scoped database with export and backup. Never expose database service-role keys in client code.

## Delivery order
- Phase 1: chat-only UI; remove all voice controls and speech code.
- Phase 2: replace the brittle single-response matcher with modular normalization, intent parsing, memory retrieval, context handling, and safe fallback.
- Phase 3: wire the reasoning layer to reminders, planner, and money tools.
- Phase 4: add persistent conversation and memory storage, backup/restore, and privacy controls.
- Phase 5: build Malayalam/Manglish evaluation cases and measure accuracy before expanding features.

## Acceptance criteria
- No microphone, speech synthesis, or voice-only UI remains in the chat.
- JARVIS can answer from explicit saved profile facts and previous turns.
- Follow-up questions use the relevant conversation context.
- Task and money actions are parsed, previewed, and confirmed before saving.
- Unknown questions receive an honest limitation message.
- A regression test suite covers Malayalam script, Manglish, English, typos, dates, amounts, and follow-up questions.
- No AI model download or third-party AI API is introduced without a separate explicit decision.
