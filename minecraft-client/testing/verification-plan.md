# Verification plan and current test status

## Existing test/build constraints

- Baseline `cd mod && ./gradlew test --no-daemon` was attempted before implementation. It stopped immediately: `JAVA_HOME is not set and no 'java' command could be found in your PATH.` No Java compilation or Minecraft runtime test has passed in this environment.
- There is no `mod/src/test` test suite at baseline. Existing Java source is significant but no mod test harness was present.
- Do not treat source inspection, JSON linting, or an unavailable Gradle test run as completion.

## Automated checks to add

1. Pure-Java unit tests for bounded telemetry: positive finite damage only, interval mean, event cap, per-item counts, absent mean for one/zero events.
2. JSON schema fixture tests for reports and config load/fallback; verify no profile/server identifiers.
3. Session integration in a real 1.21.11 integrated client: sword and spear drills, Mace smash, explosive cart, duel; confirm callbacks and report result consistency.
4. HUD smoke test with HUD shown/hidden, toggle/restart preference, disconnect, no active session and custom UI scale.
5. Compatibility test in `prodClient` with remapped jar and no dev-only classpath.

## Controlled mechanics experiments

- Record target health and AFTER_DAMAGE values for armor/toughness, protection, Breach, Density, cooldown fractions, hit immunity and shield states.
- For knockback, measure pre-hit/post-hit velocity with target input disabled; repeat grounded and airborne.
- For reach, vary target boxes/pose and both interaction-range attributes. Do not use player-origin Euclidean distance as the only measure.
- For spear, test jab min/max range; material cooldown; charge phase, orientation, relative velocity, mount state; Lunge eligibility/cost; jab→charge and item-switch sequences.
- For mace, test fall distance around threshold; exact vanilla damage; Density/Breach/critical branches; active elytra; Wind Burst and wind-charge setups.
- Use multiple trials and publish ranges/medians with game version, config and equipment fixture.

## Performance/stability audit

Profile a 60-minute idle practice session and active high-entity-count crystal/cart session; monitor client frame time, integrated-server tick time, heap/GC, report file count and bridge queue. Current telemetry has fixed O(1) event updates and 40-entry retained event deque per active session. It does no scans. Validate no report-writing exception can terminate gameplay and no client render callback touches live entities.

## Acceptance status

| Stage | State |
|---|---|
| Research and source survey | Initial targeted research recorded; unresolved source/version questions listed; not exhaustive |
| Architecture | Existing code reviewed and described |
| Foundation implementation | Telemetry/report/HUD changes made; not yet compiled |
| Practice modules/UI breadth | Existing drill suite retained; additional analyzers/report browser not built |
| Real-client tests | Not run |
| Performance/stability | Not run |

Release gate: all required build + controlled-client tests must run successfully before describing this client as production-ready.
