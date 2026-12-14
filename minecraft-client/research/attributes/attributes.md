# Attributes and equipment switching

## Attribute composition

Minecraft Java combat values derive from entity attributes plus modifiers attached to currently equipped items/components and active effects. `attack_damage`, `attack_speed`, `attack_knockback`, `knockback_resistance`, and interaction/attack range are distinct attributes. Modifier operations and equipment slots matter; an item label is not a final effective stat. The 1.21.11 item-component API represents item attribute modifiers with `AttributeModifiersComponent` entries and slots.

**Version-pinned references:** Yarn [`AttributeModifiersComponent`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/component/type/AttributeModifiersComponent.html), [`EntityAttributeInstance`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/attribute/EntityAttributeInstance.html), [`EntityAttributes`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/attribute/EntityAttributes.html), `ItemStack#getAttributeModifiers` mappings.

## Attribute swapping

Equipment swap is a change in selected item/equipped item state. The resulting effective attribute set changes as vanilla updates equipment; a “swap” does not imply attack cooldown is preserved or reset in a particular way on every weapon. Effects that depend on current main hand, attack-strength timer, held-slot packet order, or current use stack must be isolated in tests. The existing spear drill can evaluate player timing but must not teach an unverified cooldown exploit as a guaranteed rule.

## Inspection plan

For each sample, record: registry item id; exact components; selected slot; effective attribute values before/after; attack-strength scale (when an API-safe accessor exists); tick index; server accepted damage; target armor/toughness/effects. Store attributes as observed facts, not as a recalculated “expected hit” unless the complete version-specific damage pipeline is implemented.

## Interactions and limitations

- Modifiers can be additive, multiplied-base, or multiplied-total; do not sum all values naïvely.
- Equipment slot restrictions and custom item components can override vanilla assumptions.
- Enchantment effects may be attributes or event-triggered damage effects, not ordinary item attributes.
- HUD values are informational and should not advise or perform automation.

**Confidence:** high for component and attribute APIs (Yarn 1.21.11 docs); medium for each described switch timing until observed in a real 1.21.11 client.
