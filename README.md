# Turtle Optimizer

A client side **zero ping** mod for Minecraft 1.19.2 (Fabric), by **Endiq**. Everything that normally
waits for a server round trip is predicted locally and reconciled when the server's answer arrives, so
actions feel like you are playing on 0 ms.

> Turtle Optimizer is a standalone mod (`turtleoptimizer`). It shares no mod id, mixin config, package
> or assets with `walksycrystaloptimizer`, so the two are not linked — install one or the other. Running
> both would apply every prediction twice.

## What it optimizes

| Optimizer | What becomes instant |
| --- | --- |
| **Anchor** | Respawn anchors explode the moment you click; bed explosions in the nether/end too, both halves removed and the blast played locally. |
| **Crystal** | Crystals place, break and detonate with no round trip. |
| **Projectile** | Pearls, snowballs, eggs, potions, arrows, bolts and tridents fly instantly with vanilla physics. |
| **Firework** | Elytra fireworks: the rocket exists locally the instant you use it, so the boost starts immediately. |
| **XP bottle** | The bottle flies at once and splashes where it will land, on the exact tick it gets there. |
| **Potion** | Splash and lingering potions burst with the server's own world event at the predicted landing spot. |
| **Consumable** | Food finishes on the client tick it runs out: the item leaves your hand and the hunger bar moves immediately. |
| **Totem** | The pop (particles, chime, floating totem) plays the moment the health packet confirms it, and the consumed stack leaves your hotbar right then. |
| **Totem anti-ghost** | Extra movement updates after a pop so the server cannot briefly re-show a totem you already used. |
| **Hit** | The target is re-picked on the mouse press with vanilla's own raycast and reach, so a click never misses because the crosshair was a frame old. |
| **PvP** | The client's 10 tick local anti-spam cooldown can no longer swallow a swing. Reach and the server's attack strength are untouched. |
| **Mace** | Smash attacks: the fall state is synced before the attack so a crit is not lost to the server thinking you were on the ground. |
| **Input** | Movement is reported twenty times sooner, so the server's copy of you is not a tick behind. |
| **Item use** | The client's 4 tick local repeat can no longer swallow a right click (extreme level only). |
| **Render (CPvP)** | Frame time: the decorative particle tail is bounded, and the bound tightens as the level rises (1200/24 blocks at normal, 500/12 at extreme). `alwaysShow` particles - blasts, totems, crits, damage - are never touched. |

## CPvP frame time

> **On the 60 fps target:** this reduces a real per-frame cost, but it is not a renderer and it cannot
> promise a number. Frame rate in a fight is dominated by render distance, simulation distance, entity
> distance and shaders, with particle work on top. If you are still short after this, those settings are
> where the next win is - not another hook.

The optimizers above remove latency. This one is about the frame budget, because latency is cold comfort
at 40 fps.

Every live particle is ticked on the client thread, checked against the world, and rebuilt into a vertex
buffer whenever its sheet is flushed - every frame, visible or not. Particles are batched per texture
sheet, so what this saves is per-particle CPU work, not draw call count. Vanilla's cap is 16,384 particles
and 4,096 per group, far more than a fight can usefully show.

**A type filter alone barely helps in a 1v1, and it is worth saying so.** A CPvP fight happens inside a few
blocks, and most of what fills the screen - explosion smoke, crystal blasts, totem pops - is flagged
`alwaysShow` and therefore exempt by design. So the optimizer does two things:

- **Never creates `alwaysShow`-exempt particles differently.** Explosions, totems, crits, damage and sweep
  indicators are kept at any distance, always. The filter reads `ParticleType#shouldAlwaysSpawn()`, which
  is the game's own statement about what must be visible even with particles turned down.
- **Bounds the long tail.** Decoration (smoke, block dust, crit sparks, drips, splashes) is refused once
  the budget is full, and refused past a distance. Both scale with the aggression level:

  | Level | Decoration alive | Decoration distance |
  | --- | --- | --- |
  | 1 normal | 1200 | 24 blocks |
  | 2 aggressive | 800 | 20 blocks |
  | 3 extreme | 500 | 12 blocks |

  That tail is what actually piles up in a fight, and it is what this exists to keep bounded during a
  raid, a fire, or crystal spam.

Two easy wins are deliberately **not** taken:

- **Shortening particle lifetimes.** A truncated lifetime on the wrong type makes a totem pop or a damage
  indicator vanish before you can read it.
- **Cutting the always-show particles.** They are the blast and the totem. Losing them is losing the
  information that tells you to move.

`renderOptimizer=false` turns the whole thing off and changes nothing else.

## How the prediction stays in sync

Every prediction is integrated with **the same order of operations vanilla uses**
(`pos += v; v *= drag; v.y -= gravity`), verified tick-for-tick against `ThrownEntity#tick`. When the
server's entity finally spawns, the real entity is pulled forward onto the prediction's position and
velocity instead of snapping back to your hand.

`GhostWorld` tracks blocks this mod changed locally together with the position the server still knows
about, so a follow-up click is reported against a block the server actually has. Predictions expire
after 10 seconds, on world change, or when the server contradicts them.

## Configuration

**In game:** bind **Options > Controls > Turtle Optimizer > Turtle Optimizer settings** to any key, then
press it. The screen cycles the aggression level and toggles each optimizer individually. It saves on
every click, needs no reload, and is safe to open mid-fight.

**On disk:** `config/turtleoptimizer.properties`. The screen and the file edit the same values, so you can
use either.

`.minecraft/config/turtleoptimizer.properties` is created on first launch:

```properties
level=3
anchorOptimizer=true
crystalOptimizer=true
projectileOptimizer=true
fireworkOptimizer=true
xpBottleOptimizer=true
potionOptimizer=true
consumableOptimizer=true
totemOptimizer=true
totemAntiGhost=true
hitOptimizer=true
pvpOptimizer=true
maceOptimizer=true
inputOptimizer=true
itemUseOptimizer=true
debugLogging=false
```

### Aggression levels

`level` sets how hard the mod pushes. It is `3` (extreme) by default.

| Level | Name | What changes |
| --- | --- | --- |
| 0 | off | Nothing predicts. Your per-optimizer choices are kept, so setting it back restores them. |
| 1 | normal | Every optimizer, with conservative windows: vanilla's own movement threshold, 10 s ghost expiry, 24 live predictions. |
| 2 | aggressive | Tighter movement reporting, 20 s ghost expiry, 48 live predictions, 10 s projectile life, plus the PvP cooldown clear. |
| 3 | extreme | Movement reported on any change at all, 30 s ghost expiry, 96 live predictions, 15 s projectile life, 6 extra totem updates, the item use repeat removed, 500 decorative particles within 12 blocks, and blast particles limited to one per 50 ms. |

Every knob in `Aggression` changes only **how long the client waits** or **how often it talks to the
server**. None of them changes *what* is predicted, so raising the level can make predictions live
longer and updates more frequent, but it can never make the mod predict something the server will not
do.

Set `debugLogging=true` to log every predicted action.

### Switching everything off

Setting `level=0` disables all prediction but does **not** rewrite your per-optimizer flags, so going
back to `level=3` restores exactly the set you had chosen. The file stores your preference; the level
decides whether that preference is applied.

## About the mace

Minecraft 1.19.2 **does not have a mace**. The item was added in 1.21 with the trial chambers, and it
does not exist in this version's registry, so there is nothing here for a 1.19.2 mod to speed up. The
Mace optimizer therefore implements the part of a mace that 1.19.2 does have: a **smash attack**, i.e. a
critical hit landed while falling. A crit is decided from your fall distance and on-ground state at the
moment the attack packet is processed, so on a 100 ms connection the server frequently still thinks you
were standing and the crit (and 50% of your damage) is lost. Syncing the fall state immediately before
the attack is what makes it land reliably.

## Known limits

Particle filtering reduces a real per-frame cost, but it is not a renderer. If you are still short of your
frame target, the remaining cost is almost always geometry and shaders - render distance, simulation
distance, entity distance, and whatever shader pack is loaded. Those are settings, not something a
prediction mod can fix.


* The small divergence cone on a thrown item (~0.017 blocks per axis) cannot be reproduced exactly,
  because the server rolls it with its own random seed. It is far below what is visible.
* A predicted projectile does not collide with blocks or entities locally; the server decides where it
  really stops. The prediction simply expires if it is never confirmed.
* Pearl teleportation itself is still applied by the server's position packet. The pearl's flight,
  landing burst and destination are shown locally, but the camera move arrives with the server.
* Client side block breaking is already instant in vanilla, so it is not touched.

## Other Minecraft versions

**1.19.2**, **1.21.1**, **1.21.4** and **26.2** are all complete: fifteen optimizers, the 0-3 aggression levels,
the in-game settings screen and the keybind.

See **[VERSIONS.md](VERSIONS.md)** for which jar to download, where to get it from Actions, and the one
26.2 caveat (block writes lost their flag argument, so predicted block changes cost what a normal block
change costs).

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
