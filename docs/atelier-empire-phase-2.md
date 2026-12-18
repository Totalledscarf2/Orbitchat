# Atelier Industrial Revolution Act II — Phase 2

Empire adds a moderated Firestore gallery, local favorites and collections, a
three-step creative collective, CSS and JSON exports, portable imports and
handoff to Wallpapers, Posters and Code Studio. The code handoff supplies the
selected aesthetic when creating an app. It does not modify existing apps.

## Gallery operations

Sign-in and Firebase are required. Deploy the updated firestore.rules to the
configured database before using the gallery. New submissions have status
`pending`. A trusted administrator reviews payloads in the Firebase console
and changes status to `approved`. Clients cannot approve or edit submissions.
Only approved entries are readable by signed-in users. Ratings are stored per
user. No aggregate ranking or automated moderation is provided.

Exports omit device-local artwork paths and reference images. Imported packages
receive a fresh ID. The handoff JSON describes supported destinations for future
workflow automation. Automatic schedules and a general Workflows engine remain
outside this implementation. Collections are local to the device and account.

The collective invokes the selected model three times and may incur provider
charges. The resulting report can be sent to the creative brief for review.

## Verification

Unit tests cover portable packages, sanitization and collections. Firestore
rules tests require the Firebase emulator and the existing Node test setup.
Android CI runs unit tests and assembles the debug APK. Device testing should
cover document import/export, account switching, moderation and studio handoff.
