# Networking and defensive validation

## Server-authoritative actions

A client sends input and interaction intent; the server resolves entity, range, game mode, target state, cooldown, line-of-sight, damage and resulting velocity. Packets are evidence of an attempted action, not proof of an accepted hit. The 1.21.11 release is the target; old protocol tables (for example 1.12.2) are unsuitable for current packet IDs or validation details.

**Sources:** current [Minecraft Java protocol wiki](https://minecraft.wiki/w/Java_Edition_protocol), Yarn [`ServerPlayNetworkHandler`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/server/network/ServerPlayNetworkHandler.html), [`PlayerInteractEntityC2SPacket`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/network/packet/c2s/play/PlayerInteractEntityC2SPacket.html), [`PlayerMoveC2SPacket`](https://maven.fabricmc.net/docs/yarn-1.21.11+build.4/net/minecraft/network/packet/c2s/play/PlayerMoveC2SPacket.html).

## Defensive anti-cheat research

Detection should validate server-observable sequences and constraints rather than attempt to “detect hacks” from one threshold. Useful defensive evidence includes impossible/repeated reach relative to server position and bounding boxes; attack cadence inconsistent with effective weapon cooldown; impossible weapon-state/charge transitions; implausible rotation/input packet patterns over time; and movement/velocity residuals outside collision/effect tolerances. False positives arise from latency, tick stalls, teleport corrections, knockback, elytra, vehicles, effects, custom attributes and target geometry. Validation belongs on the server, with replayable evidence and a conservative confidence model.

This repository is a client-side training mod and does not implement anti-cheat enforcement, reach/aim manipulation, combat automation or bypasses. The development goal is to teach vanilla mechanics and evaluate only the locally controlled practice world.

## Source inspection notes

- Fabric Carpet's `EntityPlayerActionPack` and fake-player support demonstrate a server-side action-pack/fake-player architecture; it is useful for understanding controlled test actors, not a reason to copy automation into the trainee client. See [Carpet source tree](https://github.com/gnembon/fabric-carpet/tree/master/src/main/java/carpet), [`EntityPlayerActionPack.java`](https://github.com/gnembon/fabric-carpet/blob/master/src/main/java/carpet/helpers/EntityPlayerActionPack.java), and [`ServerPlayerInterface.java`](https://github.com/gnembon/fabric-carpet/blob/master/src/main/java/carpet/fakes/ServerPlayerInterface.java).
- Minecraft protocol documentation is community-maintained and version updated; inspect the current protocol page alongside Yarn packet classes, not standalone legacy snapshots.

**Confidence:** high that the architecture is server authoritative and that these server validation categories matter; medium for exact anti-cheat thresholds because server implementations differ and should remain unpublished/avoid simplistic thresholds.
