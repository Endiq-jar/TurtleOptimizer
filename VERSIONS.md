# Downloading Turtle Optimizer

Four versions are built automatically, all by one workflow. Each is a separate jar — install the one that
matches your Minecraft version.

| Minecraft | Jar | Status |
| --- | --- | --- |
| 1.19.2 | `turtleoptimizer-1.2.0.jar` | full mod: all 15 optimizers |
| 1.21.1 | `turtleoptimizer-1.21.1-1.3.0.jar` | all 15 optimizers |
| 1.21.4 | `turtleoptimizer-1.21.4-1.3.0.jar` | all 15 optimizers |
| 26.2 | `turtleoptimizer-26.2-1.3.0.jar` | all 15 optimizers, with one caveat below |

**1.21.8 is not covered.** It is close to building — one call site differs — but it is not verified, so
there is no jar for it rather than a jar that might crash.

## How to download

1. Open the **Actions** tab of this repository.
2. Open the **Build** workflow — the only one now.
3. Open the newest run with a green tick.
4. Scroll to **Artifacts** at the bottom and download the one for your version:
   - `turtleoptimizer-1.19.2`, `turtleoptimizer-1.21.1`, `turtleoptimizer-1.21.4`, `turtleoptimizer-26.2`

Each artifact is a `.zip`; the jar is inside it. Pushing a `v*` tag publishes every version together as
one release.

You must be signed in to GitHub to download artifacts — GitHub requires it for every repository, not just
this one. That is why the jars are also attached to **Releases** when a `v*` tag is pushed.

## What is in each jar

### 1.19.2 — complete

All fifteen optimizers: anchor, crystal, projectile, firework, XP bottle, potion, consumable, totem,
totem anti-ghost, hit, PvP, mace, input, item use, and the CPvP particle budget.

### 1.21.1 — complete

Same fifteen optimizers as 1.19.2, same aggression defaults, same settings screen. The code is a port,
not a subset: anchor, crystal, projectile, firework, XP bottle, potion, consumable, totem, totem
anti-ghost, hit, PvP, mace, input, item use and the CPvP particle budget are all present.

### 1.21.4 — complete

Same fifteen optimizers. The differences from 1.21.1 are naming, not behaviour: the item-use action
moved package, the world's particle call changed shape, and a few accessors were renamed. The
optimizations themselves are unchanged.

### 26.2 — complete, with one honest caveat

All fifteen optimizers are here. The caveat is block writes.

For the anchor and bed predictions this mod writes blocks client-side to show the blast immediately.
The 1.19.2 and 1.21.1 builds could pass flags that skipped lighting and neighbour updates, which is
what made those writes cheap. **26.2 removed the flag argument from block writes entirely**, so there
is no way to express that optimisation any more. The writes still happen and the prediction still
works; they simply cost what a normal block change costs.

The rest of the ghost-world machinery - the overlay, the pending-update suppression, the explosion
coalescing, the particle budget - is intact and still does its job.

There is a second, subtler 26.2 difference worth knowing if you compare behaviour against 1.19.2.
Vanilla stopped routing every block change through one world method; single block updates arrive on
the packet listener now. Predictions are confirmed where the server's own update lands, so the result
is the same, but two of the old 1.19.2 hooks have no direct equivalent and were re-anchored rather
than removed. If an anchor prediction ever looks a tick late on 26.2, that is where to look first.

## Requirements

| | Fabric Loader | Java | Fabric API |
| --- | --- | --- | --- |
| 1.19.2 | ≥ 0.14.21 | 17 | 0.76.0+1.19.2 |
| 1.21.1 | ≥ 0.16.0 | 21 | 0.116.19+1.21.1 |
| 26.2 | ≥ 0.20.1 | 25 | 0.161.1+26.2 |

26.1 and later require **Java 25**. A 26.x jar on Java 21 will not start.

## Why 1.21.x uses Yarn and 26.2 does not

Worth knowing if you are reading the source. 1.21.x is still obfuscated, and Fabric API for those
versions is built against Yarn — calling a Fabric API method that takes a Minecraft type requires Yarn
names. From 26.1 Minecraft ships unobfuscated, so 26.2 uses Mojang names directly.

That is why the targets keep separate source trees rather than sharing one. They cannot share, and a
single tree with conditionals would still have to be two trees at that boundary.
