# Atelier — Industrial Revolution Act II / Phase 1

Creative Studio owns a new UUID-backed package, a brief, a selected AI model,
up to six imported private images, and a bounded 20-step undo/redo history.
Its draft is automatically stored in the existing DataStore under an owner-specific key.
Saving creates a new aesthetic in Mi Atelier and rotates the draft to a fresh identity.
The original 10D editor is now reached through the separate Transformation Studio
navigation destination from catalog/saved aesthetics.

Native Canvas samples use the existing Orbit theme and tokens. Tap typography,
icons, components and the palette to select supported inspectors. Preview representative
Home, Intelligence, Music, Singulus and Atelier panels. A neutral baseline and a
low-detail preview mode are available. The real global preview is opt-in.

Gemini uses the existing structured generator. OpenRouter supports selecting a live
text model, including vision capability checks if image references exist. Imported
images are downsampled and saved privately; generating sends them to the chosen
provider. The optional conceptual artwork is generated separately by Gemini.
Tavily research and offline Gemini fallback remain available.

The accessibility audit checks representative opaque color token pairs, not full
WCAG conformance. The inspector edits actual existing design tokens, not arbitrary
new UI hierarchies. Imported fonts, custom icon packs, arbitrary component trees,
per-element layers/dragging, and render-engine profiling are follow-up work;
department layouts are those already implemented by Orbit. No gallery, public
publishing, or Workflows features are introduced here.

## Verification
- Unit tests cover draft identity, bounded history, undo/redo, JSON recovery, contrast.
- Pull request CI runs existing unit tests and assembles the debug APK.
- Device checks: create, import reference images, restart and recover, undo/redo,
  change a layout and compare, generate with Gemini/OpenRouter, preview global then
  save, open the saved item in Transformation Studio, verify catalog unchanged,
  switch accounts and confirm that unsaved drafts do not appear across owners.
