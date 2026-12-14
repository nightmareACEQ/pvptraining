# Spear (Java 1.21.11, Mounts of Mayhem)

Mojang's release announcement is the primary source for the new weapon: [Java Edition 1.21.11](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11).

## Jab

A quick primary-action attack is a low-damage jab with knockback, material-dependent cooldown, multiple-target capability and extended reach. Mojang explicitly notes a minimum reach (too-close targets do not take damage) and extended maximum reach relative to ordinary weapons. Jab should not be modeled as a sword swing or a 3-block-only attack. Exact numeric ranges/material damage need current data/code validation, not a hand-copied wiki table.

**Source path:** `LivingEntity` spear/kinetic interaction methods, spear item components, `PiercingWeaponComponent.stab`; Yarn mappings list [`PiercingWeaponComponent`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/component/type/PiercingWeaponComponent.html), [`LivingEntity`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/LivingEntity.html). **Confidence:** high for qualitative behavior (Mojang), medium for numerical details.

## Charge / kinetic weapon

Holding secondary use starts a charge attack whose damage depends on spear material, view angle, and attacker and target velocities. While held it cycles through three stages:

1. **Engaged:** damage, knockback and potential dismount when speed thresholds pass.
2. **Tired:** damage and knockback can remain; dismount behavior ends.
3. **Disengaged:** damage may remain, but knockback/dismount behavior no longer does.

The required velocity thresholds and damage depend on component data and relative velocity projection; this is not a constant “sprint does X damage” rule. Mounted target speed/rider interactions can change results. The spear's charge ray and collision need source-level examination before implementing an analyzer. The mod does not synthesize a charge or send inputs.

**Source path:** Minecraft 1.21.11 `LivingEntity` / kinetic weapon component and spear item data; Mojang's notes above. **Confidence:** high for phases and dependencies; medium for exact calculation pending tests.

## Lunge

Lunge is spear-exclusive and jab-triggered. The player is propelled forward in the facing direction, with the greatest horizontal travel when looking level. It does not trigger in several disallowed states such as elytra gliding, water and riding; hunger/saturation costs/eligibility are version- and snapshot-sensitive.

**Version note:** 1.21.11 was developed through 25w41a onward; Lunge's exhaustion/durability behavior was revised across snapshots. Do not apply a 25w41a cost to 1.21.11 release. Mojang release notes and the exact bundled enchantment effect data govern the released behavior; the older launch snapshot is history only.

**Source path:** `PiercingWeaponComponent.stab` and Lunge enchantment/effect data; current [Minecraft Wiki Lunge revision](https://minecraft.wiki/w/Lunge); [Mojang 1.21.11 notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11). **Confidence:** high for jab-only and direction interaction; medium for exact hunger conditions/cost until a real client test.

## Cross-weapon sequencing and swap claims

A jab-triggered Lunge can add velocity that is then present when a subsequent charge begins, but damage depends on velocity projection and charge stage; this is not an instantaneous guaranteed damage increase. The catalog's spear swap drill explicitly teaches quick switching, but its “previous item's charged cooldown” explanation is not yet proven. Item attribute changes, server tick order, selected slot update and active use state must be measured separately. No automated switching or attack input is implemented.

## Controlled spear test matrix

- Jab target distances just below/at/above minimum and maximum; vary target hitbox/pose.
- Compare each material at fixed cooldown and facing; record accepted damage/knockback separately.
- Charge while stationary, sprinting, airborne, mounted/elytra where allowed; reverse relative target velocity and change yaw/pitch.
- Record stage transitions and repeated ray contacts while holding use.
- Lunge I/II/III at horizontal vs pitched angles, grounded vs airborne, and valid/invalid hunger, water, ride, glide states.
- Perform jab→charge with delays and capture selected-stack attributes, velocity, stage, and accepted damage. Repeat with and without a rapid weapon swap.
