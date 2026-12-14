# Client architecture and repository audit

## Existing project shape (inspected before edits)

The repository is already a product, not a blank mod template:

- `mod/`: Java 25 Fabric Loom mod targeting MC 26.3, official Mojang names (no mappings/remap), loader 0.20.1, Fabric API 0.166.2+26.3. Common/server classes live in `src/main/java`; client-only classes live in `src/client/java`. `PVPTraining` owns the integrated-server training world; `PVPTrainingClient` owns client lifecycle and the local WebSocket bridge.
- `session/`: `Session` lifecycle plus `DrillSession`, `DuelSession`, `SessionManager`; specific drill scoring and bot setup.
- `bot/`, `world/`: server-side practice targets and arenas.
- `app/`: Electron companion dashboard and local IPC bridge; `shared/catalog.json` is the common activity catalog.
- `Progress`: account-independent local progress persistence.

This architecture is intentionally retained; combat observation was added at the existing `Session.onPlayerHit` boundary rather than introducing an event bus or a parallel module framework.

## Thread boundaries

- Integrated server mutates sessions and telemetry on the server thread.
- Client HUD renders on the render/extraction path and reads a volatile immutable-by-convention `Live.session` JSON snapshot replaced by the server publisher.
- Existing WebSocket callbacks hop into `Minecraft.execute` / server execution path before modifying world state.
- Report writing happens at session termination from the session owner thread; config writing is local and atomic-replace based.

Do not mutate nested JSON after publishing it. Do not let network threads touch Minecraft entities. Any future asynchronous I/O should snapshot data first and bound queues.

## Architectural responsibilities

- `Session`: owns common lifecycle, bounded telemetry and local report export.
- `CombatTelemetry`: small server-thread-only accumulator; preserves recent event history with a hard cap.
- `CombatHud`: client-only read-only display, keybind, and preference persistence.
- `Live`: existing snapshot transport between session and bridge/HUD.
- `Progress`: skill-tree aggregates; stays separate from rich per-run analysis reports.

## Existing-client source study

Meteor Client was examined in source, not just its README: `systems/modules/Modules.java` (module registry/category organization and global event subscription integration), `systems/modules/Module.java` (activation/deactivation, settings, keybind and serialization contract), and `systems/config/Config.java` (central settings). This is a large general-purpose utility client with a distinct module/event/config/UI framework. PVPTraining should not clone its automation-heavy feature set; the useful lessons are explicit lifecycle, serialized settings, central registration, and avoiding leaked event subscriptions.

Fabric Carpet source was inspected: `EntityPlayerActionPack` models scheduled actions and the `ServerPlayerInterface` fake-player mixin contract; this repository uses its own server-side bot/player approach. Carpet's automation architecture is studied only for test-world bot behavior, not adopted for automating the trainee's attacks.

## Version strategy

The mod currently hard-locks Minecraft 26.3 in metadata. Keep a single version target until CI compiles/runs actual clients. Place version-dependent mechanics behind small explicit adapters only when a second supported release exists; avoid speculative compatibility abstraction now.

## Roadmap (stages not skipped silently)

- **Research stages 1–4:** initial mechanics, advanced techniques, mace/spear, codebase/Fabric/client study documented with confidence labels; exact numeric and integration questions remain in testing plan.
- **Stage 5:** existing project architecture audited; session/client boundaries documented.
- **Stage 6:** added bounded event telemetry, local report persistence and read-only HUD.
- **Stages 7–8:** existing drills/app UI were retained; advanced stats, scenario coverage and configurable HUD layout are not complete.
- **Stages 9–10:** the project now has a Java 25 GitHub Actions build path for the 26.3 toolchain. Compile errors and runtime API changes are being resolved; a successful compile is only the first gate, and real-client/performance checks remain before release.
