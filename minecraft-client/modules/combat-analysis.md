# Combat analysis module (implemented subset)

## Data path

`PVPTraining` already receives `ServerLivingEntityEvents.AFTER_DAMAGE` and attributes training damage to the trainee. The existing session callback now records each positive event passed into a bounded `CombatTelemetry` accumulator. Direct trainee damage is attributed by attacker identity; certain drill explosion paths use the pre-existing scoring proxy (explosions reaching the drill dummy count as trainee events even if attacker attribution is absent). Drill and duel overrides call the shared base implementation before their existing scoring logic.

## Metrics

- Positive trainee-attributed damage events during live session (not attempted swings).
- Total post-event damage amount passed by Fabric callback.
- Mean ticks between these events, only when there are at least two.
- Event counts keyed by the held item's registry id at callback time.
- Last 40 events: session tick, target entity type, held item id, damage.
- Local JSON report written at end/interruption under `~/.pvptraining/reports/`.
- Live JSON snapshot consumed by the HUD and existing bridge state.

No personal UUID/name or multiplayer server history is recorded. Config is in Fabric's `config/pvptraining-client.json`; it stores only a schema number and HUD visibility boolean.

## Known semantics

A damage event is not guaranteed to equal one mouse click or one swing: explosions/area attacks can affect several entities, hurt immunity can reject attacks, and different mechanics may attribute damage differently. Counts therefore use the clear label **damage events**; no accuracy, critical hit, knockback, attack speed, reach, or technique-recognition score is inferred. Item id is captured at callback time and can be an imperfect proxy for source weapon (e.g. delayed explosion damage).

## Report schema (v1)

```json
{
  "schema": 1,
  "minecraft": "1.21.11",
  "startedAt": "ISO-8601 timestamp",
  "endedAt": "ISO-8601 timestamp",
  "durationTicks": 1234,
  "mode": "sword",
  "session": "session label",
  "result": "summary",
  "analysis": {
    "damageEvents": 0,
    "damageDealt": 0.0,
    "meanTicksBetweenDamageEvents": 0.0,
    "eventsByWeapon": {},
    "recentEvents": []
  }
}
```

`meanTicksBetweenDamageEvents` is omitted when no interval sample exists. `recentEvents` is capped at 40 for each report; all-time history is not loaded into memory. Atomic temporary-file replacement is used where supported. Write failures are logged without crashing the session.

## Planned analysis, not yet implemented

Actual hit/attempt ratio requires attack-attempt instrumentation and explicit definitions for block break, shield, projectiles and area attacks. Critical recognition requires hooking the actual attack branch (not guessing from state after damage). Knockback visualization requires pre/post velocity samples. Attribute inspection needs a read-only display of effective values/components. Weapon comparison needs fixed target/gear fixtures. Technique recognition should remain explanatory/manual or score only explicit drill conditions, not label a live multiplayer player. Practice scenario expansion should be based on verified formulas and repeatable tests.
