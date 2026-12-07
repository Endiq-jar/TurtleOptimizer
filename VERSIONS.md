# Downloading Turtle Optimizer

Three versions are built automatically. Each one is a separate jar — install the one that matches your
Minecraft version.

| Minecraft | Jar | Status |
| --- | --- | --- |
| 1.19.2 | `turtleoptimizer-1.2.0.jar` | full mod: all 15 optimizers |
| 1.21.1 | `turtleoptimizer-1.21.1-1.3.0.jar` | **partial**: particle optimizer + settings screen |
| 26.2 | `turtleoptimizer-26.2-1.3.0.jar` | **partial**: particle optimizer + settings screen |

## How to download

1. Open the **Actions** tab of this repository.
2. Pick the workflow for your version:
   - **Build** → the 1.19.2 jar
   - **Build 1.21.1 - 26.2** → both the 1.21.1 and 26.2 jars
3. Open the newest run with a green tick.
4. Scroll to **Artifacts** at the bottom and download:
   - `turtleoptimizer-1.21.1`
   - `turtleoptimizer-26.2`

Each artifact is a `.zip`; the jar is inside it.

You must be signed in to GitHub to download artifacts — GitHub requires it for every repository, not just
this one. That is why the jars are also attached to **Releases** when a `v*` tag is pushed.

## What is in each jar

### 1.19.2 — complete

All fifteen optimizers: anchor, crystal, projectile, firework, XP bottle, potion, consumable, totem,
totem anti-ghost, hit, PvP, mace, input, item use, and the CPvP particle budget.

### 1.21.1 and 26.2 — partial, not a full port

These contain the parts that compile against those versions:

- **CPvP particle budget** — the frame-time optimizer
- **Settings screen** with the aggression level and every per-optimizer toggle
- **Keybind** under Options → Controls

The **fourteen prediction optimizers are not in these jars yet.** They were written against 1.19.2 and
1.21.1 changed what they rely on: `Entity.world` is now private and reached through `level()`,
`ClientWorld.addEntity` has a different signature, and several item and entity helpers moved. Each needs
rewriting rather than renaming.

The config file and settings screen still list all fifteen features, so turning one on does nothing in
these builds — there is no prediction code behind it. This is deliberate: the screen and config stay
stable when the rest is ported.

## Requirements

| | Fabric Loader | Java | Fabric API |
| --- | --- | --- | --- |
| 1.19.2 | ≥ 0.14.21 | 17 | 0.76.0+1.19.2 |
| 1.21.1 | ≥ 0.16.0 | 21 | 0.116.19+1.21.1 |
| 26.2 | ≥ 0.20.1 | 25 | 0.161.1+26.2 |

26.1 and later require **Java 25**. A 26.x jar on Java 21 will not start.

## Why 1.21.1 uses Yarn and 26.2 does not

Worth knowing if you are reading the source. 1.21.1 is still obfuscated, and Fabric API for that version
is built against Yarn — calling a Fabric API method that takes a Minecraft type requires Yarn names. From
26.1 Minecraft ships unobfuscated and Fabric stopped publishing Yarn, so 26.2 uses Mojang names directly.

That is why the two targets keep separate source trees rather than sharing one. They cannot share.
