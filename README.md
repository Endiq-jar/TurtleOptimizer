# Turtle Optimizer

A client side **zero ping** mod for Minecraft 1.19.2 (Fabric), by **Endiq**. Everything that normally
waits for a server round trip is predicted locally and reconciled when the server's answer arrives, so
actions feel like you are playing on 0 ms.

> Turtle Optimizer is a standalone mod (`turtleoptimizer`). It shares no mod id, mixin config, package
> or assets with `walksycrystaloptimizer`, so the two are not linked — install one or the other. Running
> both would apply every prediction twice.

## What it optimizes

| Feature | Vanilla behaviour | With this mod |
| --- | --- | --- |
| **Respawn anchor** | Charging is predicted, but the explosion is server only, so the anchor stays on screen for a full ping. | The anchor turns to air, explodes and plays its sound/particles the instant you click. The server's late confirmation is swallowed. |
| **Crystal placement** | `EndCrystalItem` only spawns the entity in the server branch, so nothing is visible until the spawn packet arrives. | A client crystal appears immediately and the real one adopts its animation when it arrives. |
| **Crystal breaking** | The crystal and its explosion wait for the server. | Crystal vanishes and explodes locally at once; the attack packet is still sent. |
| **Ender pearl** | Invisible flight, then a teleport a ping later. | The pearl flies locally with vanilla's exact physics and plays its landing burst where it will land. |
| **Snowball / egg / bottle / potion** | Invisible until the spawn packet. | Thrown locally the moment you right click. |
| **Bow / crossbow / trident** | Arrow appears after the round trip. | Arrow, bolt and trident launch on release using the exact draw progress. |

## How the prediction stays in sync

Every prediction is integrated with **the same order of operations vanilla uses**
(`pos += v; v *= drag; v.y -= gravity`), verified tick-for-tick against `ThrownEntity#tick`. When the
server's entity finally spawns, the real entity is pulled forward onto the prediction's position and
velocity instead of snapping back to your hand.

`GhostWorld` tracks blocks this mod changed locally together with the position the server still knows
about, so a follow-up click is reported against a block the server actually has. Predictions expire
after 10 seconds, on world change, or when the server contradicts them.

## Configuration

`.minecraft/config/turtleoptimizer.properties` is created on first launch:

```properties
anchorOptimizer=true
crystalOptimizer=true
projectileOptimizer=true
debugLogging=false
```

Set `debugLogging=true` to log every predicted action.

## Known limits

* The small divergence cone on a thrown item (~0.017 blocks per axis) cannot be reproduced exactly,
  because the server rolls it with its own random seed. It is far below what is visible.
* A predicted projectile does not collide with blocks or entities locally; the server decides where it
  really stops. The prediction simply expires if it is never confirmed.
* Pearl teleportation itself is still applied by the server's position packet. The pearl's flight,
  landing burst and destination are shown locally, but the camera move arrives with the server.
* Client side block breaking is already instant in vanilla, so it is not touched.

## Building

Locally, with JDK 17:

```bash
./gradlew build
```

The remapped jar lands in `build/libs/turtleoptimizer-<version>.jar`.

## Automatic builds

`.github/workflows/build.yml` builds the mod on GitHub Actions:

* every push to any branch and every pull request — the jar is uploaded as a workflow artifact
  (`turtleoptimizer-<version>`), kept for 90 days;
* pushing a tag such as `v1.2.0` additionally publishes a GitHub release with the jar attached.

The Gradle cache is persisted between runs, so repeat builds pull the Minecraft jar, mappings and
dependencies from cache instead of re-downloading them. The version comes from `mod_version` in
`gradle.properties`, so bumping it there is all a release needs.

```bash
git tag v1.2.0 && git push origin v1.2.0
```
