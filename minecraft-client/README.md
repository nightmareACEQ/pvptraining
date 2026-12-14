# PVPTraining technical knowledge base

Research snapshot: **Minecraft Java Edition 1.21.11**, Yarn `1.21.11+build.4`, Fabric API `0.141.3+1.21.11`, Java 21. Research first; implementation is intentionally restricted to controlled practice-world diagnostics and training. No aim/attack automation, reach alteration, packet spoofing, or protection bypass is part of this project.

## Index

| Folder | Topics |
|---|---|
| [`research/combat`](research/combat/vanilla-combat.md) | Attack attributes/cooldown, damage order, armor, hit immunity, reach, shields, equipment, enchantments |
| [`research/advanced-techniques`](research/advanced-techniques/pvp-techniques.md) | Sprint reset, W/S-tap, jump reset, spacing, strafing, weapon swaps, mace/spear transitions |
| [`research/mace`](research/mace/mace.md) | Smash threshold and formula, Density, Breach, Wind Burst, elytra and wind-charge interactions |
| [`research/spear`](research/spear/spear.md) | Jab, kinetic charge phases, reach, Lunge conditions and 1.21.11 snapshots |
| [`research/attributes`](research/attributes/attributes.md) | Attribute composition, equipment swaps, modifiers, runtime inspection |
| [`research/movement`](research/movement/movement.md) | Velocity, knockback, fall tracking, movement and controlled measurements |
| [`research/networking`](research/networking/networking.md) | Server authority, attack/movement packets, validation and defensive anti-cheat principles |
| [`research/timing`](research/timing/timing.md) | Tick cadence, cooldown, hurt time, snapshots, synchronization limits |
| [`architecture`](architecture/client-architecture.md) | Existing mod audit, client/server boundaries, component responsibilities and staged roadmap |
| [`modules`](modules/combat-analysis.md) | Implemented session analysis, report schema, HUD behavior and explicit non-goals |
| [`ui`](ui/hud-and-settings.md) | HUD/keybind/settings persistence and renderer constraints |
| [`testing`](testing/verification-plan.md) | Test matrix, available validation, known unverified integration cases |
| [`references`](references/sources.md) | Primary/secondary sources, examined code locations, video review protocol |
| [`version-compatibility`](version-compatibility/1.21.11.md) | Version pin, Yarn/API compatibility notes and known drift |

## Evidence and confidence convention

- **High**: Mojang release notes, version-specific Yarn Javadocs/mappings, or the actual 1.21.11 Fabric API source were directly checked.
- **Medium**: Minecraft Wiki technical articles or reputable player explanations corroborate an implementation detail, but a version-pinned bytecode/source confirmation is still needed.
- **Low / unresolved**: snapshot-era, community-only, or contradictory claim. It is explicitly not used as a hardcoded mechanic.

A “damage event” in the implementation means a positive `ServerLivingEntityEvents.AFTER_DAMAGE` event passed into the active session callback. Direct trainee damage is attributed by the existing server callback; some drill explosion scoring paths deliberately use a proxy attribution rule because explosions may not retain the trainee as attacker. It does not claim to count swings, blocked attacks, whiffs, packets, criticals, or all multiplayer damage. The session report is an instrument, not a server-side truth oracle or anti-cheat verdict.

## Delivery status

This repository already had a training-focused Fabric mod, integrated-world sessions/bots, desktop companion, and progress storage. This change adds a bounded session-damage telemetry stream, local JSON combat reports, and a persisted toggleable read-only telemetry HUD. It does **not** claim to have completed every requested research or ten-stage project gate: controlled real-client tests and full module/UI breadth remain open items in the testing plan.
