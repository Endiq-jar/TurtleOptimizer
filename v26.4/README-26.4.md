# Turtle Optimizer — Minecraft 26.4 port

This directory is a **separate module** for Minecraft 26.4. It does not share a build, a toolchain or
a source tree with the 1.19.2 mod at the repository root, and the two are built by different workflows.

## Why it has to be separate

26.4 is not a version bump of 1.19.2 — it is a different platform:

| | 1.19.2 (root module) | 26.4 (this module) |
| --- | --- | --- |
| Obfuscation | obfuscated | **unobfuscated from 26.1** |
| Mappings | Yarn `1.19.2+build.28` | **none — Mojang official names** |
| Loom plugin | `fabric-loom` (remapping) | `net.fabricmc.fabric-loom` (non-remapping) |
| Jar task | `remapJar` | plain `jar` |
| Gradle | 7.4.2 | 9.8.2 |
| Loom | 0.12.x | 1.19.7 |
| Java | 17 | **25** |
| Loader | 0.14.21 | 0.20.1 |
| Fabric API | 0.76.0+1.19.2 | 0.169.0+26.4 |

Fabric stopped publishing Yarn after 1.21.11, and no mod from 1.21.11 or earlier runs on 26.x without at
least a recompile. The 1.19.2 module at the repository root is untouched and still builds.

## What is in this first cut

- Config (`OptimizerConfig`) — same semantics and same file, so the two modules cannot disagree about
  what `level=3` means.
- Aggression table (`Aggression`) — identical numbers to the 1.19.2 module.
- Settings screen (`OptimizerScreen`) — ported to 26.4's `HeaderAndFooterLayout` / `LinearLayout` system.
  26.4 no longer positions widgets by coordinate, so this follows the layout pattern rather than setting
  x/y, which would drift on resize.
- Keybind — `KeyMapping` + `KeyMappingHelper` (was `KeyBinding` + `KeyBindingHelper`).
- Particle optimizer (`ParticleEngineMixin`) — the CPvP frame-time filter.

## Verified, not guessed

Every build parameter above was taken from Fabric API's own `26.4` branch and the official example mod.
The keymapping API, `ClientTickEvents`, the `Screen`/layout pattern and the particle API were read from
those sources directly. `ParticleEngine.createParticle` and its `particles` field both survive under the
same names from 1.19.2, which is why the particle optimizer is the one piece that ports without redesign.

## NOT verified

**Every remaining Minecraft member name.** No mapping file and no decompiled 26.4 source is reachable
from the environment this was written in, and there is no local JDK, so CI is the only compiler. The new
`Build 26.4` workflow compiles this module on Java 25 and reports failures.

The first CI runs established that the workflow itself is sound (JDK 25, Gradle, permissions all fine)
and that the build then fails — the failure is currently **inside the Gradle/Minecraft dependency
resolution stage**, not yet at javac. That means the module has not compiled at all yet. Do not treat any
of the Java in here as validated.

## Not ported yet

The fourteen prediction optimizers from the 1.19.2 module — anchor, crystal, projectile, firework, XP
bottle, potion, consumable, totem, hit, PvP, mace, input, item use. They need the entity, packet and
projectile APIs, which is most of the remaining work and carries the most unknowns. `OptimizerFeature`
already lists them all so the config and screen stay stable when they land.

## Notable 26.4 renames already applied

`MinecraftClient` → `Minecraft`, `ClientWorld` → `ClientLevel`, `ClientPlayNetworkHandler` →
`ClientPacketListener` (and its packet handlers are `handleX`, not `onX`), `KeyBinding` → `KeyMapping`,
`KeyBindingHelper` → `KeyMappingHelper`, `InputUtil` → `InputConstants`, `ParticleManager` →
`ParticleEngine`, `ParticleEffect` → `ParticleOptions`, `ParticleTextureSheet` → `ParticleRenderType`.

## Building

```bash
cd v26.4
./gradlew build
```

Requires JDK 25. Produces `turtleoptimizer-26.4-<version>.jar` in `build/libs`.
