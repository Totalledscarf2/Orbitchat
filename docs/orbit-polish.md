# Orbit Polish

- Chat: per-conversation in-memory drafts, actual model footer in focused chat, duplication, seven-second deferred deletion with undo. Existing Markdown selection and context retry remain.
- Model picker: input/output prices, capabilities; existing favorites and recent filters remain. Key verification already exists in Keys.
- Code Studio: single-file language and logical path, unsaved changes, generation clock, retry of pre-commit failures using original prompt/aesthetic and unchanged app/model/settings.
- Atelier: existing live preview, saved aesthetic visual cards and blur-tint slider retained; individual palette resets and additional Material color transitions.
- Android: section persistence, short navigation fades, subtle haptics, optional local completion notifications (Account), in-app release notes. Notifications require permission and a running process.

Known limitations: build/tests not run locally; conversation copies do not duplicate attachment binaries or rebill usage; draft retention is ViewModel-scoped; undo does not persist across process death; no true wallpaper blur radius added; existing blur tint slider retained.
