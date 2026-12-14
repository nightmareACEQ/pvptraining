# Vanilla Java combat mechanics (target 1.21.11)

Each mechanic below states what is known and what this project does not infer from it.

## Attack attributes and cooldown

- **Mechanic:** melee strength is attribute-driven. `attack_damage` and `attack_speed` are effective values after base values and equipped-item/status modifiers. The conventional full recharge duration is approximately `20 / effectiveAttackSpeed` game ticks (20 TPS nominal); real cooldown state belongs to the player’s attack-strength tracker, not wall-clock time. Early attacks are weakened; the commonly documented base-damage curve is `0.2 + 0.8p²`, where `p` is cooled attack strength in `[0,1]`. Enchantment damage does not necessarily use the same scaling as base damage.
- **Source path:** 1.21.11 Yarn [`PlayerEntity`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/player/PlayerEntity.html), [`LivingEntity`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/LivingEntity.html), `EntityAttributes`; current technical overview [Melee/attack speed](https://minecraft.wiki/w/Attack_speed).
- **Interactions:** changing the main hand changes the active attribute set and the player attack-strength cooldown context. An attribute swap can therefore alter both derived speed and current attack readiness; do not equate client HUD animation with server-side acceptance.
- **Limitations:** fractional tick/recharge rounding, haste/fatigue, item modifiers, target-specific invulnerability, and version changes make a universal “wait exactly N ticks” macro inaccurate. The telemetry records ticks between accepted damage events, not attack-strength values.
- **Version/confidence:** 1.21.11 / high for attribute-driven model (Yarn); medium for summary formula pending direct controlled verification against the exact mapped implementation.

## Damage and critical hits

- **Mechanic:** the vanilla attack pipeline combines effective attack damage, cooldown scaling, conditional critical/sprint/sweep behavior, enchantment or effect damage, and target mitigation. Critical melee attacks are conditional and apply a 1.5× component in Java; sprint knockback is a distinct branch that can conflict with crit/sweep logic. Mace smash modifies the attack separately; see [mace notes](../mace/mace.md).
- **Source path:** `PlayerEntity` attack methods; `LivingEntity` damage handling and enchantment hooks; [Minecraft Wiki damage](https://minecraft.wiki/w/Damage), [attack cooldown](https://minecraft.wiki/w/Attack_cooldown).
- **Interactions:** falling alone is not sufficient evidence of a crit. Cooldown, grounded state, sprinting, fluid/climbing/vehicle state, status effects, target type and weapon special behavior matter. Client-visible particles and post-hit player state are not a reliable replacement for recording the actual vanilla branch.
- **Limitations:** this mod deliberately does not label a hit “critical” based on fall distance in a post-damage callback. There is no critical counter in the new telemetry yet.
- **Version/confidence:** 1.21.11 / high for general Java combat conditions; exact conditions should be checked in mapped source before implementing a classifier.

## Target hurt immunity / invulnerability frames

- **Mechanic:** after damage, living targets have a short `hurtTime`/recent-damage window. A smaller incoming hit is generally discarded during the window; a stronger hit may apply only the excess over the previous hit amount. This is not a simple guarantee that every second swing can never land.
- **Source path:** 1.21.11 Yarn [`LivingEntity` hurt and damage members](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/LivingEntity.html), `DamageTracker`; [Minecraft Wiki Damage](https://minecraft.wiki/w/Damage).
- **Interactions:** attack cooldown and hurt immunity are separate state machines. High damage can change which repeat damage is accepted, while armor/absorption may change observed health loss.
- **Limitations:** do not infer “attack failed” only from unchanged health: shield blocks, event filtering, absorption, damage type, and other mechanics can intervene. Combat reports count only positive post-mitigation AFTER_DAMAGE events.
- **Version/confidence:** 1.21.11 / high for implementation members, medium for the player-facing summary; precise tick constants are version-sensitive.

## Reach and hitboxes

- **Mechanic:** attacks are server-validated against target geometry and effective interaction/attack range. The bounding box matters: distance to entity origin is not the same as distance to the nearest hitbox point. 1.21.11 introduces/uses attack-range components/attributes in the API surface, so older “always 3 blocks” rules are incomplete.
- **Source path:** 1.21.11 Yarn [`LivingEntity.getAttackRange`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/LivingEntity.html), [`AttackRangeComponent`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/component/type/AttackRangeComponent.html), [`Box`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/util/math/Box.html); Mojang’s [1.21.11 spear release notes](https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21-11).
- **Interactions:** spear jab has its own minimum and maximum interaction range; entity scale, pose, eye position, target box and line-of-sight constraints may change practical geometry.
- **Limitations:** no reach modification is implemented. Client raycasts and combat log output are not proof of server acceptance. The old 1.12 protocol page is not an authority for current packet IDs or reach semantics.
- **Version/confidence:** 1.21.11 / high for 1.21.11 API existence and spear’s extended/minimum reach from Mojang; exact attack validation expression needs dedicated source verification.

## Armor, toughness, protection, Breach

- **Mechanic:** armor and toughness reduce physical hit damage with a damage-dependent effective-armor clamp; Protection-family enchantments apply a separate damage reduction path. Absorption and resistance are separate layers. The frequently documented armor expression is `effective = clamp(armor - damage/(2 + toughness/4), armor*0.2, 20)` followed by `damage * (1 - effective/25)`; confirm whether a specific damage-type path reaches it before using it as a prediction.
- **Source path:** `LivingEntity` damage/armor methods; 1.21.11 [`LivingEntity` mappings](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/LivingEntity.html); [Minecraft Wiki armor](https://minecraft.wiki/w/Armor), [Breach](https://minecraft.wiki/w/Breach).
- **Interactions:** Breach reduces armor effectiveness, not the victim’s displayed armor value and not protection enchantment points. Blast protection and explosion resistance are not interchangeable with melee armor mitigation.
- **Limitations:** formulas are unsuitable for predicting exact damage if target enchantments, effects, absorption, damage tags or item-specific hooks are unknown.
- **Version/confidence:** Java 1.21.11 / medium-high (formula is established; exact 1.21.11 branches need source-level test).

## Knockback and velocity

- **Mechanic:** attack knockback combines the attacker's knockback strength, sprint-hit state, enchantment contributions, target knockback resistance, grounded/airborne state and an applied velocity impulse. Receiving velocity later can be changed by the target’s own movement and server correction.
- **Source path:** `LivingEntity` knockback methods and `Entity` velocity; [Minecraft Wiki knockback](https://minecraft.wiki/w/Knockback_(mechanic)); see [movement research](../movement/movement.md).
- **Interactions:** sprint resets affect the special sprint hit and its spacing value; jump reset is a receiver-side timing/velocity technique, not armor reduction. Shields may block the hit, and 1.21.11 spear charge uses kinetic velocity-relative logic instead of ordinary jab semantics.
- **Limitations:** a single before/after position delta mixes knockback with player input, collision, friction, gravity and tick order. This build does not yet claim a knockback vector visualizer.
- **Version/confidence:** Java 1.21.11 / medium; test in a controlled local world with movement input isolated.

## Shields, weapons and equipment

- **Shield:** Java shield blocking has a raise delay (historically five ticks / 0.25 s), directional coverage and damage-source exceptions; axes can disable active shields, with cooldown behavior. Check component-based 1.21.x blocking instead of assuming pre-1.21.5 code paths. [Minecraft Wiki Shield](https://minecraft.wiki/w/Shield), [Blocking](https://minecraft.wiki/w/Blocking).
- **Weapons:** sword, axe, mace and spear have different attack/charge rules and attribute components. Axes trade speed for high per-hit damage and can shield-disable; sword sweeping is conditional; mace smash and spear charge are special attacks.
- **Equipment switching:** item slot selection is not a free combat “stat swap.” Vanilla updates equipment attributes and attack state through ordinary input/action flow. Measure selected stack, effective attributes and accepted damage in a controlled test before drawing conclusions.
- **Version/confidence:** 1.21.11 / medium-high; Mojang’s 1.21.11 release notes are authoritative for spear abilities, while current Wiki pages are secondary for shield component transitions.

## Enchantments and projectile/support interactions

Sharpness contributes generic damage; Smite/Bane are target-type conditional; Knockback modifies impulse; Protection-family enchantments mitigate matching damage types. Density, Breach and Wind Burst are mace-specific; Lunge is spear-specific. Incompatibilities, limits, item eligibility and enchantment component APIs must be checked per version. Ender pearls are projectiles with a use cooldown and teleport/fall-damage consequences; wind charges can provide vertical launch/mobility and are useful for training mace height. These are gameplay effects, not reasons to automate actions.

**Confidence:** high for official Mojang spear-release mechanics and Yarn-mapped API names; medium for broad enchantment descriptions; exact damage arithmetic needs exact-version test fixtures. Sources: [Minecraft Wiki enchantments](https://minecraft.wiki/w/Enchanting), [Mace](https://minecraft.wiki/w/Mace), [Spear](https://minecraft.wiki/w/Spear), [Ender Pearl](https://minecraft.wiki/w/Ender_Pearl), [Wind Charge](https://minecraft.wiki/w/Wind_Charge).
