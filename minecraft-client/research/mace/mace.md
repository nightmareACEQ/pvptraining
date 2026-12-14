# Mace (Java 1.21.11)

## Smash eligibility and fall-distance damage

The exact 1.21.11 decompiled `MaceItem` source defines `canSmashAttack(entity)` as `fallDistance > 1.5 && !isFallFlying()`. In `getAttackDamageBonus`, for a direct living attacker with that condition, the fall bonus is `4h` through 3 blocks, `12 + 2(h-3)` through 8, and `22 + (h-8)` above 8. Density is added through `EnchantmentHelper.modifyFallBasedDamage(...)*h`. This is the fall-based bonus added to the attack; it is not itself the full final health loss. The same source's `postHurtEnemy` resets fall distance after a successful smash, while its hurt handling adjusts vertical velocity and marks the current impulse to ignore accumulated fall damage.

The piecewise expression is therefore `F(h) = 4*min(h,3) + 2*min(max(h-3,0),5) + max(h-8,0)`, with `h` the pre-impact `fallDistance`. Density contributes `0.5 * enchantmentLevel * h` for the standard Density effect (level V: +2.5 per fall block). Final health loss still depends on the surrounding attack calculation, critical branch, armor/toughness, protection, effects, absorption, hurt immunity and target-specific hooks.

- **Relevant implementation:** [MCP-Reborn decompiled 1.21.11 `MaceItem.java`](https://github.com/dawalishi0396/mc-1.21.11-/blob/main/main/java/net/minecraft/world/item/MaceItem.java), especially `createAttributes`, `canSmashAttack`, `getAttackDamageBonus`, `postHurtEnemy` and smash knockback. This is a third-party decompilation inspected as a research aid, not an official source distribution.
- **Corroboration:** Yarn `LivingEntity`/`PlayerEntity`, [Minecraft Wiki Mace](https://minecraft.wiki/w/Mace), [Density](https://minecraft.wiki/w/Density).
- **Version:** Java 1.21.11. 1.21 final changed smash fall scaling, reduced Density from snapshot values, normalized mace attributes/durability. Snapshot formulas are not release formulas.
- **Limitations:** fall-distance rounding, critical conditions and exact attack ordering deserve dedicated in-game tests. Existing drills use entity damage reports for scoring, not a duplicate formula engine. Decompiled implementation provides formula evidence but is not an official source distribution or a substitute for testing the pinned Yarn build.
- **Confidence:** high for threshold and fall bonus because exact 1.21.11 decompiled source was inspected and corroborated by technical references; medium for full damage ordering, which still needs in-game fixture tests.

## Smash-area knockback

The inspected source defines a 3.5-block radius around the attacked entity, filters out the attacker/target/allies, marker armor stands, and creative-flying players, then computes horizontal strength from `(3.5 - distance) * 0.7`, doubled when the mace user has fallen more than 5 blocks and scaled by `(1 - target knockback resistance)`. The push also includes a vertical component. This is separate from the mace's direct hit damage and from Wind Burst's launch of the attacker. Nearby recipient position, ally rules, resistance and server velocity handling matter.

**Source:** same `MaceItem.java` link above, `knockbackPredicate` / `getKnockbackPower` / `knockback`. **Confidence:** high for source implementation; testing still needed for the resulting observed velocity after collision/input.

## Density vs Breach

Density raises smash raw damage with height; Breach reduces armor effectiveness by 15 percentage points per level according to current Wiki technical description (Breach IV = 60%). They are mutually exclusive in ordinary survival enchanting. This is a tactical choice: Density's value grows with fall distance, while Breach specializes in armored targets and can matter on grounded hits. Do not claim the former always beats the latter—target armor, fall height, protection and hit timing decide it.

**Source:** [Density](https://minecraft.wiki/w/Density), [Breach](https://minecraft.wiki/w/Breach), release-era snapshots for historical changes. **Confidence:** medium-high.

## Wind Burst and chain setup

Wind Burst applies an upward burst when the smash successfully triggers; higher levels provide stronger launch and can support chained smashes. It is not equivalent to a wind charge in implementation, and launch height is affected by movement/physics and positioning. It does not create a guaranteed damage multiplier. A smash can reset/alter fall damage state; Wind Burst chains need a fresh safe descent. Wind charges provide a separate mobility/launch route and can set up fall distance.

**Interactions:** elytra state, ceiling, ground contact, target position, nearby entities and game tick order affect the next smash. Use actual observed damage and fall-distance samples; avoid fixed “blocks per level” claims as exact trajectories.

**Sources:** [Mace](https://minecraft.wiki/w/Mace), [Wind Burst](https://minecraft.wiki/w/Wind_Burst), [Wind Charge](https://minecraft.wiki/w/Wind_Charge). **Confidence:** high for effect category, medium for exact launch strength/physics.

## Equipment, enchantments and practical limits

- The inspected 1.21.11 decompiled `MaceItem.createAttributes()` uses +5 attack damage and -3.4 attack speed in the main hand. With vanilla player base values this yields 6 attack damage and 0.6 attack speed (about 33.3 ticks of full recharge nominally). The former “0.5 attack speed” wording appears in development-version summaries; the release-target source and current item table support 0.6. Runtime inspection is still preferable when other mods/data components modify attributes.
- Density/Breach/Smite/Bane compatibility and Sharpness eligibility should be validated against 1.21.11 enchantment data; do not apply a blanket “all weapons use the same enchantments” assumption.
- Netherite armor's knockback resistance, shields, totems, pearls and wind charges materially change the training context.
- Enchanted equipment is part of each test fixture: log item/enchantment components with the conditions, not just the display name.

## Controlled mace test matrix

1. Same target, no armor/effects, unenchanted mace; vary fall distance around 1.5 and integer thresholds.
2. Re-run with Density I/V, then Breach IV against fixed armor/toughness/protection.
3. Separate critical and non-critical smash cases and measure health delta plus `AFTER_DAMAGE` amount.
4. Test elytra active vs removed, Slow Falling, wind-charge launch, Wind Burst levels, and landing without a successful smash.
5. Record exact 1.21.11 item attributes at runtime, including any modded component changes; verify the +5/-3.4 source modifiers resolve to expected player values.
