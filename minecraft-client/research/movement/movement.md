# Movement, knockback, and combat measurement

## Velocity model

Entity motion is a three-dimensional velocity that is modified by input acceleration, gravity, friction, collision, fluids, status effects and combat impulses. An observed displacement over a full tick is not the knockback vector. To isolate knockback, measure pre-hit velocity, post-hit velocity at known tick boundaries, and input/ground/collision conditions. Do not use client-predicted motion alone as the authoritative result.

## Sprint, W/S taps, strafe

Sprint attacks can add knockback and consume/reset sprint state. W-tap is a human timing action that releases/restarts forward movement; S-tap adds a short backward input to manage spacing. Strafing changes relative position and aim demands but does not increase attack reach. Their quality should be assessed by accepted hit spacing, opponent recovery window, mutual trade count and target distance. Avoid reporting technique labels from movement state alone.

## Jump resets

Jumping at the moment of an incoming hit may change how grounded/airborne knockback is applied. Treat effectiveness as a test question, not “no KB.” Capture target velocity and landing times across repeated trials with equivalent approach vectors. No automatic input, jump timing, or velocity modification is implemented.

## Mace fall tracking

Mace smash depends on fall distance at impact and flight state. Track the player entity's server-side fallDistance and glide state at the exact attack processing point to validate; post-damage callbacks may occur after vanilla resets state. The training drill currently uses score-event conditions and is not a universal diagnostic.

## Visualization and safety

The current feature does not draw opponent ESP, tracers or through-wall indicators. A future knockback practice view should use only local practice entities and actual server-side pre/post position samples, be disabled outside the owned integrated training world, and distinguish position delta from applied velocity.

**Sources:** Yarn [`Entity`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/Entity.html), [`LivingEntity`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/entity/LivingEntity.html); [Minecraft Wiki knockback](https://minecraft.wiki/w/Knockback_(mechanic)), [Java PvP tutorial](https://minecraft.wiki/w/Tutorial:PvP_(Java_Edition)). **Confidence:** high for stateful movement/velocity model; medium for community technique outcomes.
