# Tick timing and combat synchronization

Minecraft simulation normally advances at 20 ticks per second, but a tick is not a fixed wall-clock promise under lag. Client rendering can run at a different frame rate. Inputs may be sampled, queued and processed in separate client/server phases. Use server tick counts for training event intervals; keep wall-clock timestamps only for human report ordering.

## Separate timing systems

- **Weapon cooldown:** depends on effective attack speed and attack-strength state; switch/use behavior is implementation-specific.
- **Target damage immunity:** hurt-time/recent-damage filtering is independent from the attacker's weapon cooldown.
- **Spear charge phases:** use-hold duration and relative velocity influence effect phase and kinetic collision.
- **Mace smash:** fall state at the hit point, not simply the tick of leaving a ledge, is relevant.
- **Network ordering:** packets are handled on server thread; selected slot, movement and entity-interact actions may arrive/execute with tick-dependent order.

## Measurement rules

Use a repeatable integrated-world target, freeze unrelated bot logic, log each tick boundary and record server-accepted damage. Repeat each scenario. Report distributions (median/range), not a single lucky frame. Client-side attack animation and visual hand swing are not accepted-hit evidence. This implementation records only the tick interval between positive damage callbacks, which is explicitly a hit-event interval and not click CPS or attack cooldown.

**Sources:** Fabric [client tick/key mapping guidance](https://docs.fabricmc.net/develop/key-mappings); Yarn [`RenderTickCounter`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/client/render/RenderTickCounter.html), [`DamageTracker`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/damage/DamageTracker.html); [Minecraft Wiki attack cooldown](https://minecraft.wiki/w/Attack_cooldown). **Confidence:** high for distinct timing domains; medium for exact path order pending tests.
