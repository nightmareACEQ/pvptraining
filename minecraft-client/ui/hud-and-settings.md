# HUD, client modules and settings

## Implemented client modules on Minecraft 26.3

The client entrypoint registers a small `ClientModuleManager` and four real, independent, read-only modules:

| Module | Category | What it displays | Default shortcut |
|---|---|---|---|
| Combat Analysis | Combat | Active local practice session's accepted damage-event telemetry | H |
| Target Range | Visuals | Eye-to-nearest-point distance on the vanilla targeted hitbox, plus target name/health | G |
| Movement Readout | Movement | Local player's current horizontal/vertical velocity, grounded/airborne and sprint state | M |
| Weapon Timing | Weapons | Held item and vanilla attack-cooldown progress; local practice world only | N |

The modules do not synthesize player input, attack, switch items, expand reach, alter the hit result, or send packets. HUDs render through Fabric's 26.3 extraction API before chat. The range and weapon panels are limited to the locally hosted practice world; movement data is the local player's own state.

## ClickGUI

Right Shift opens the dark module GUI. It has category navigation, a search box, individual toggles, current key labels, a Practice Lab entry, a settings/profile page and accent-theme selection. The vanilla Options → Controls list is the source of truth for rebinding; Minecraft persists those key mappings in its own options. Module state and three local profiles are stored atomically in `config/pvptraining-client.json`.

The interface remains an initial increment rather than the complete requested premium editor: drag positioning, per-HUD scale/coordinates, animated transitions, color-picker widgets, numeric sliders, dropdown controls and a report browser are not implemented. The current four modules are real and functional, not catalog placeholders.

## Performance and data rules

HUD draw callbacks read the existing local player or immutable-by-convention session snapshot and do not scan entity lists. The movement and weapon displays derive values from vanilla client entities. No opponent data is recorded outside the vanilla entity currently under the crosshair, and range/weapon diagnostics only render in the local practice world. Client settings are local JSON; no profile or HUD configuration is uploaded.

## 26.3 API boundary

The project targets Minecraft 26.3, Java 25, Fabric Loader 0.20.1 and Fabric API 0.169.4+26.3, with Mojang's unobfuscated names. Key mappings use `InputConstants` SDL-era constants and HUDs use `GuiGraphicsExtractor`/`DeltaTracker`. Do not carry older GLFW key numbers, Yarn names or immediate `GuiGraphics` HUD signatures into this target without checking the pinned dependency.
