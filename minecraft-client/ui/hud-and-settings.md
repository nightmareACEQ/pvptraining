# HUD, client modules and settings

## Screenshot-inspired ClickGUI

Right Shift opens five compact category columns—Combat, Movement, Render, Player, Misc—with translucent charcoal panels, rounded corners, pink/purple accents, a search field and a Practice Lab shortcut. Each real module has an independent toggle and Controls key mapping. Right-clicking a module opens its individual settings panel. Misc provides profiles, theme selection and a configurable potion-expiry warning. Module settings and profiles are saved atomically in `config/pvptraining-client.json`; Minecraft stores key mappings in its normal options file.

## Implemented modules (26.3)

| Category | Module | Actual data shown / setting |
|---|---|---|
| Combat | Combat Analysis | Positive session-attributed damage events, damage total, mean event interval; optional weapon breakdown. Local practice sessions only. |
| Combat | Weapon Timing | Current held item and vanilla attack cooldown percentage. Displayed only in the local practice world; setting controls held-item label. |
| Movement | Movement Readout | Local player's velocity, ground/air and sprint states. Displays blocks per second or blocks per tick. It never changes input or velocity. |
| Render | Target Range | Eye-to-nearest-point distance on the entity hitbox selected by vanilla's targeting ray, target name and living health. Precision is configurable. Local practice world only. This is not extended reach. |
| Player | Potion Tracker | Local player's active effect names, amplifier and remaining duration, sorted by soonest expiry; configurable global warning threshold. |
| Player | Player Status | Local player's actual health, absorption, armor value and held item; armor/item lines are independently toggleable. |

Empty module categories are not populated with fake entries. Misc contains actual configuration controls rather than pretend modules.

## Safety and data semantics

No module synthesizes attack/movement input, selects targets for attacks, switches items, alters reach/hit results, sends combat packets, or bypasses server protection. The readouts are observational; target-range and weapon-timing panels are restricted to a locally hosted practice world. Potion and self-status displays read only the local player. The ClickGUI search is local and does not query GitHub/YouTube from the game.

A “damage event” is the event passed to the existing session analysis callback—not a click, attempted swing, accuracy measure or anti-cheat verdict. The target-range value is a geometric distance to the nearest hitbox point for the entity vanilla already selected, not permission to hit at that distance.

## Still open

The reference-style five-column layout is implemented, but the complete visual editor is not: panels/HUDs are not user-draggable, HUD scale/coordinates are fixed, transitions are not animated, and there is no RGB color picker or built-in source browser. The knowledge material remains version-scoped Markdown under `minecraft-client/`; no remote GitHub/YouTube integration is claimed. Advanced critical-hit/knockback instrumentation remains unimplemented until exact 26.3 hooks and semantics are verified.

## 26.3 API boundary

Target: Minecraft 26.3, Java 25, Fabric Loader 0.20.1, Fabric API 0.169.4+26.3 and Mojang unobfuscated names. Key mapping uses 26.3 `InputConstants` SDL-era constants; GUI/HUD uses the 26.3 extraction path (`GuiGraphicsExtractor`, `DeltaTracker`, `HudElementRegistry`). Verify against the pinned API before porting any 1.21.11 Yarn/GLFW examples.
