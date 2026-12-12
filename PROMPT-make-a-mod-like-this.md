# Prompt: Build a client-side game-feel mod (Turtle Optimizer)

A reusable, self-contained brief. Hand this to an AI coding agent (or a developer) to build a
**client-side latency-hiding / frame-time mod** for a Java game with a mod loader, shipped for
several game versions at once.

Everything below is calibrated from a real project that took this exact shape: a Fabric mod for
Minecraft that predicts client-side actions so the local player sees them instantly, shipped as
separate jars for **1.19.2, 1.21.1, 1.21.4 and 26.2**. The **"Traps"** section is the most valuable
part — every item in it is a bug that shipped, crashed, and cost a full build cycle to find.

---

## 1. The product

Build a mod that removes *client-side waiting* without changing what the server is told. The premise:

> The client often knows what is about to happen and still refuses to show it until the server
> confirms. That delay is pure latency added on top of real latency.

The mod predicts the local consequence of an action, shows it immediately, and reconciles when the
authoritative result arrives. It never sends the server anything it would not have sent on its own,
and it never grants reach, damage, or information the player does not already have.

**The one rule that keeps this honest:** the mod changes *how long the client waits* and *how often
it talks to the server*, never *what* it predicts. A higher aggression level must never make the mod
predict something the server would not do.

---

## 2. Features

Ship all of these unless the target version lacks the mechanic (see §7). Each is one toggle.

### Action prediction
| Feature | What it does |
| --- | --- |
| **Anchor** | Respawn anchors and beds explode the moment you click |
| **Crystal** | End crystals place and break the moment you click |
| **Projectile** | Pearls, snowballs, eggs, potions, arrows, tridents fly instantly |
| **Firework** | Elytra fireworks spawn the instant you use one |
| **XP bottle** | Experience bottles fly and splash immediately |
| **Potion** | Splash/lingering potions burst where they land, instantly |
| **Consumable** | Food is eaten on the client tick it finishes |
| **Totem** | Totem pops instantly, no flicker |
| **Mace** | Smash attacks land instantly |

### Input and timing
| Feature | What it does |
| --- | --- |
| **Hit** | Hits register on the tick you click, without extra reach |
| **PvP** | Attack swings are not dropped by the client cooldown |
| **Input** | Movement is sent to the server sooner |
| **Item use** | Using items is not throttled by the client's local repeat delay |

### Rendering
| Feature | What it does |
| --- | --- |
| **Render** | CPvP frame time: decorative particles dropped, gameplay particles kept |

### Anti-ghost
| Feature | What it does |
| --- | --- |
| **Totem anti-ghost** | Extra updates so a totem never ghosts |

---

## 3. Architecture

### Aggression levels (0–3)
A single global level scales every tuning value. Default **3 (extreme)**. Values that must exist:

- `ghostExpiryMillis` — how long a local block change survives before the server's silence is taken as
  a contradiction. `NORMAL=10_000`, `AGGRESSIVE=20_000`.
- pending-update suppression window — `NORMAL=5_000`, `AGGRESSIVE=10_000`.
- explosion coalescing window — `NORMAL=5_000`, `AGGRESSIVE=8_000`.
- particle budget — `NORMAL=1200`, `AGGRESSIVE=800`.
- decoration cut-off distance — `NORMAL=24²`, `AGGRESSIVE=20²`.
- firework lifetime — `NORMAL=4_000`, `AGGRESSIVE=6_000`.

**Gating:** some features are level-locked. PvP requires level ≥ 2; item use requires level 3.

### Config
- Plain `.properties` file, one key per feature, plus `level`.
- Feature list comes from **one enum** (`configKey`, `description`) so the config file, the debug log
  and the settings screen cannot drift apart.
- Resolve the level **before** reading per-feature flags: `isEnabled()` consults the level, so reading
  flags first evaluates them against the default.
- Backwards compatibility: if `level` is absent but `aggressive` is present, map `true → extreme`,
  `false → off`.
- **Persist the preference, not the effective value** — saving while the level is off must not wipe
  per-feature settings.

### Settings screen
In-game GUI reachable from a keybind (unbound by default — stealing a key silently causes conflicts).
Build the keybind **inside** `onInitializeClient`, not in a static initialiser: keybinds must be
registered after the client's options exist, and doing it statically produces a crash that only
appears on some launch orders.

### Ghost world
For predicted block changes: write locally, show immediately, suppress the server's echo, and expire
the local write if the server never confirms. Every predicted entity that enters the world must leave
through the world's entity manager, or stale lookups stay behind.

---

## 4. Multi-version strategy — the decision that matters most

**Do not build one source tree with conditionals. Build one module per version, each with its own
source tree.** A preprocessor (e.g. Stonecutter) looks attractive and is the wrong call here, because
the versions do not share an API in the way it needs.

The actual constraint:

- **Up to the last obfuscated release:** the modding API is built against **Yarn** names. Calling any
  API method that takes a game type requires Yarn names. A Mojang-mapped tree cannot call it.
- **From the first unobfuscated release:** the game ships Mojang names, mappings are gone, and the
  build uses a non-remapping loader plugin.

So the versions split into two families that **cannot** share a tree, and within a family the API
still moves enough that per-module trees are simpler than conditionals.

Layout that worked:

```
build-1.21.1/   Yarn, remapping loader plugin,   release 21
build-1.21.4/   Yarn, remapping loader plugin,   release 21
build-26.2/     Mojang names, non-remapping,     release 25
src/            1.19.2 (root project)            release 17
```

Every module: own `gradle.properties`, own `build.gradle`, own `settings.gradle`, own wrapper.

> **Never copy a shared source tree over a per-module tree in CI.** An earlier workflow did, and it
> silently reverted every port on every run.

Java trade-off worth copying: the **build JVM** can be newer than the **target release**. The loader
plugin needed Java 25 to run even when the mod targets a Java 21 game, so build with 25 and set
`options.release` per module.

---

## 5. Verification — build your own checker before you need it

**The compiler cannot check most of what a mod framework resolves at runtime.** Everything below is a
*string* that the framework looks up when the game launches. It compiles green and crashes the game.

Write a checker and run it in CI on every build. The one that worked:

### `probe-names` — dump member lists from the real game jar
- Read the **class file constant pool directly** (no `Class.forName`, no classloader, no transitive
  supertypes needed).
- Derive the class list **from the source**: scan `@Mixin(Target.class)` and resolve through each
  file's own imports. A hard-coded table is wrong for one mapping family.
- Emit `### fully.qualified.Class`, then one line per member: `M name (descriptor)`, `F name (descriptor)`.
- Emit the **class's own superclass and interfaces** too — see the generic-erasure trap in §6.

### `verify_mixin_names.py` — check the source against that dump
Exit non-zero on any miss. Checks that earned their place:

1. **Mixin target exists** in the dump.
2. **Injected method name exists** on the target.
3. **Shadowed field name exists** on the target.
4. **`@At` descriptor targets exist** (`Lpath/To/Class;member(...)`).
5. **Callback type matches the target's return type.** A void target takes `CallbackInfo`; anything
   else takes `CallbackInfoReturnable<T>`. This is a *hard* rule and it is not a name — parse each
   `@Inject` handler's last parameter and compare with the probe's descriptor.
6. **No non-private members in a mixin class.** The framework merges everything non-private into the
   target and rejects the ones it will not merge. `@Shadow` declarations are exempt; they name an
   existing member rather than adding one.

### Two things the checker cannot do — know them
- **Generic arguments are erased.** A shadow declared `Map<K, Queue<V>>` against a real
  `Map<K, Group>` has the identical descriptor. Nothing static can catch it; report which versions
  contain the changed value type instead, and avoid shadowing mutable collections at all.
- **Runtime-only invariants** (an entity must have an id before it is hashed or added to the world)
  are invisible. Test the feature, not the build.

---

## 6. Traps — every one of these shipped and crashed

Grouped by cause. Treat this as the acceptance list.

### Mod-framework traps
| Symptom | Cause | Fix |
| --- | --- | --- |
| `Invalid descriptor ... CallbackInfoReturnable is required!` at launch | Handler took `CallbackInfo` for a method that returns a value | Match the callback type to the return type |
| `contains non-private static method ...` | A `public static` helper on a mixin class | Mixins may only contain **private** members; put public API in a normal class |
| `@Shadow field X was not located` | Stale name from another mapping family | Checker item 3 |
| `ClassCastException: Group cannot be cast to Queue` at the first particle | Shadowed a collection whose **generic argument** changed | Don't shadow mutable collections; keep your own counter |
| Crash only on some launches (keybind not registered) | Registered keybind in a static initialiser | Register inside `onInitializeClient` |

### Game-object lifecycle traps
| Symptom | Cause | Fix |
| --- | --- | --- |
| `IllegalStateException: Tried to access entity ID before ID assignment` | Locally built entity added to the world without an id | Assign an id **at construction** |
| …same, one line earlier, from `HashMap.put` | Map keyed by the entity; `put()` hashes it; `hashCode()` reads the id | Assign the id **before the entity is used as a key** |

The general rule the second one taught: **it is not `addEntity` that needs the id — it is the first
time anything touches the entity.** Hashing is the least obvious such touch.

### UI traps
Building a screen from a value captured before a reload, rather than looked up at open time.

---

## 7. Version pinning

Keep an authoritative table per version: mappings/lack of them, loader plugin, modding-API version,
loader version, Java release.

```properties
# example shape
minecraft_version=...
yarn_mappings=...          # omit entirely for unobfuscated versions
loom_version=...
fabric_api_version=...
loader_version=...
java=...
```

**Do not ship what you have not verified.** If a target does not build and pass the checker, either
finish it or say plainly that it is not covered — never ship an unverified jar. A version that is
"close to building" is worthless next to a version that is verified.

Also: a feature can be **absent from an older target**. The mace does not exist before 1.21, so the
1.19.2 jar legitimately has fourteen optimizers and the others have fifteen. Document that rather
than faking it.

---

## 8. CI

**One workflow, a matrix over versions.** Per target:
1. Checkout, set up the JDK the build needs.
2. **Verify** — probe the real jar, run the checker. Fail before compiling.
3. Build with `-Xdiags:verbose`.
4. On failure, re-emit errors **as annotations**: `::error title=javac <ver>::<line>`.

`-Xdiags:verbose` is not optional. It makes the compiler list **every candidate overload and why each
was rejected**. Without it, "no suitable method found" says what broke but not what would work, and
every fix becomes a guess plus a two-minute round trip.

### Reporting constraint worth copying
If the maintainer works from a phone or restricted environment, **annotations are the only reliable
failure channel** — log files, artifact zips and job summaries may all be unreachable. Make the
workflow emit annotations for: compiler errors with their continuation lines, the build tool's
"What went wrong" block, the checker's failures, and the resolved dependency errors.

### Artifacts
One jar per target, 90-day retention, `if-no-files-found: error`. Upload the build log only on
failure.

---

## 9. Budget for infrastructure flakiness

Real, observed, and not the mod's fault:
- Maven Central returns `HTTP 429` under load → the job fails resolving a plugin dependency.
- A resolve step can produce **no output** at all when the loader plugin cannot resolve itself, which
  presents as "probe output not found" rather than as the real cause.

Handle it: make the failure message name the likely cause, and re-run before concluding the code is
broken. Confirm rather than assume — an empty re-run commit is cheaper than debugging a phantom.

---

## 10. Definition of done

- [ ] Every listed target builds **and** passes the name/callback/visibility checker against its own jar.
- [ ] Every feature has a toggle; the level genuinely gates the ones it should.
- [ ] Settings are reachable in game without editing a file.
- [ ] No `@Shadow` on a mutable collection.
- [ ] Every locally built entity has an id **before** it is stored in any collection or added to the world.
- [ ] Every mixin class contains only private members (plus `@Shadow`s).
- [ ] One workflow builds all targets; a tag releases all jars together.
- [ ] Unsupported versions are stated as unsupported, with the reason, in the user-facing docs.
- [ ] Each jar is verified loadable, not merely compiled.

---

## 11. Tone for the deliverable

Explain *why* in the code, not just *what*. Every non-obvious decision above was learned from a crash,
and the comment is what stops the next person reintroducing it. Prefer a stated limitation over a
silent difference; prefer "not covered" over an unverified jar.
