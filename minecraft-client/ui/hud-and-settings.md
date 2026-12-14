# HUD and settings

The new client HUD is deliberately small and opt-in-by-toggle rather than a custom screen framework:

- Registered through Fabric API `HudElementRegistry` before the vanilla chat layer.
- Displays session name, positive damage-event count, recorded damage, mean accepted-event tick interval, and most-used item in the current telemetry sample.
- Shown only when a session analysis snapshot exists and the vanilla HUD is visible.
- Keybind **H** toggles overlay; it is registered in the controls menu under `PVPTraining: Combat analysis`.
- Preference is persisted in `config/pvptraining-client.json` with temp-file + atomic move fallback.
- Rendering reads an existing snapshot and has no entity scans, world queries, disk I/O, or allocations beyond the small display formatting path per frame. Later optimization may cache formatted strings on snapshot changes.

This is a HUD, not the requested complete configuration menu. The Electron app remains the broader session/catalog/progress interface. Custom HUD positioning, theme editor, attribute screen, graphs, report browser and report deletion UI are not implemented.

API note: this project uses Yarn mappings. For 1.21.11 the Fabric API HUD element signature is `DrawContext` plus `RenderTickCounter` in Yarn terms; Fabric API source branch for 1.21.11 uses Mojang names `GuiGraphics` and `DeltaTracker` before Loom remapping. HUD implementation must be compiled against the exact dependency, not copied from latest 26.x docs without checking names.
