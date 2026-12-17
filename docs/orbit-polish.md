# Orbit Polish — first pass

- Chat drafts are retained per conversation during the ViewModel lifetime. Actual assistant model IDs are shown in focused chat. Conversation history can duplicate chats (usage is not re-billed).
- Model picker shows separate input/output prices and capability labels; preserves existing favorites/recent filters.
- Code Studio labels its single HTML/CSS/JS file, allows copying its logical path, indicates unsaved changes, and displays elapsed time while generation is visible.
- Individual palette resets use the Cosmic Glass default, matching the existing full palette reset. Navigation uses short fades, native haptics and remembers the last section per account.
- Existing selection, API key test, retry, preview and blur controls remain.

Pending: deletion undo, background completion notifications, dedicated Code Studio retry and a full in-app release notes surface. Android compilation and interaction tests are required before merging.
