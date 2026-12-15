# TurtleOptimizer — crystals, anchors, totems and consumables

Client mod for Fabric with crystal, respawn-anchor, totem and consumable prediction features. The custom hand-authored vector icon (`assets/optimizer/icon.svg`) and its PNG game-menu version are retained. Stonecutter is configured for exactly Minecraft **1.21.1, 1.21.4, 1.21.11, 26.2 and 26.3**; `./gradlew buildAndCollect` is intended to collect one version-specific mod jar per target under `build/libs/1.2.0/`. Java 21 is required for 1.21.x, and Java 25 for 26.x. The current Java sources and mixin targets are still based on older Minecraft internals, so the matrix is build scaffolding—not a compatibility guarantee—until the per-version ports compile and their mixins are verified. The build retains `checkPredictions` for standalone prediction-state regression checks.

Aim at obsidian or bedrock with end crystals in your main hand. Hold use to place, attack to break targeted crystals, or both to repeat. After a hit the client checks the crosshair again before trying a replacement. A preview is **not** a target: the server must send a real crystal before it can be attacked. Server tick rate, latency, reach, inventory, damage and server rules still apply. Use held inputs only where permitted.

## Settings

Launch once, edit `config/turtleoptimizer.properties`, then restart Minecraft. All boolean switches default to `true`. Older config files use the defaults for any missing keys.

| Key | Behavior |
| --- | --- |
| `preview` | Render a local crystal on accepted placement. Keep its rotation and bob when the real crystal arrives. Disable to wait for server visuals. |
| `instantBreak` | Hide a hit crystal, play its explosion sound and ignore it for targeting and crystal placement while awaiting confirmation. |
| `fastInput` | Enable crystal-specific client cooldown resets, held attacks and immediate replacement. Avoid repeating the same pending placement. |
| `instantAnchors` | Master switch for anchor prediction, charged-anchor use delay reduction and local explosion audio. |
| `anchorMode` | `VISUAL` (default), `COLLISION`, `FULL`, or `OFF`. See below. |
| `predictAnchorTerrain` | Predict nearby terrain destruction in `VISUAL` and `FULL` modes. Turn off for anchor-only prediction. |
| `totemAntiGhost` | Refresh local slot listeners and first-person models on totem hand changes, including server corrections. |
| `instantTotems` | Preview the local player's revival effects and hearts on receipt of the activation packet. |
| `instantConsumables` | Fast-forward client-side eat/drink actions to their vanilla finish path on the next player tick. |
| `hideExplosionParticles` | Hide explosion particles and emitters, including non-crystal explosions. |
| `deferExplosionMeshes` | Route important chunk rebuilds near crystal and anchor blasts through Minecraft’s background worker queue to avoid render-thread stalls. |
| `timeoutTicks` | Prediction lifetime in client ticks (default `12`, about 600 ms at 20 TPS; range `2`–`60`). Raise this if previews disappear before confirmation. |

For **crystal placement visuals only**, leave `preview=true` and set `instantBreak`, `fastInput`, `instantAnchors`, `totemAntiGhost`, `instantTotems`, `instantConsumables`, `hideExplosionParticles` and `deferExplosionMeshes` to `false`.

## Respawn anchors

The default `VISUAL` mode hides a detonated anchor and its outline locally but leaves collision and targeting intact. The other modes follow the behavior of [HCsCR’s anchor options](https://github.com/VidTu/HCsCR/blob/main/src/main/java/ru/vidtu/hcscr/config/BlockMode.java):

- `COLLISION`: leave the anchor visible and targetable but temporarily omit its collision for the local player only. No terrain preview.
- `FULL`: predict removal of the anchor itself in the client world inside vanilla's sequenced interaction. This changes collision and targeting. Vanilla reconciles the anchor when the server acknowledges the action. Use `VISUAL` if you want it to remain solid.
- `OFF`: vanilla anchor interactions, no anchor prediction. Explosion particle settings are independent.

`VISUAL` and `FULL` use the normal interaction packet, not a second explosion request. After the packet is sent, the terrain preview traces 1,352 directions using the upper end of vanilla's randomized strength range. This favors immediate feedback, **not exact crater accuracy**. Water can dampen the prediction. The preview skips block entities, fluids and unbreakable blocks. It substitutes air only during chunk mesh building; neighboring world blocks and collision are never overwritten. Hidden surfaces appear once the background chunk mesh rebuild completes. The affected blocks are cached during ray tracing, so each block state is read at most once per prediction. Renderers that replace vanilla chunk meshing may bypass this effect.

Explosion block changes use vanilla’s lower-priority mesh queue near the blast, avoiding synchronous nearby-chunk rebuilds that can freeze frames. The actual explosion list, block corrections, changed states, expiry and world changes clear temporary masks. Wrong guesses can briefly hide blocks that survive. Server damage and actual destruction are never predicted by this mod.

## Consumables

With `instantConsumables=true`, the client moves active eat/drink items to their final use tick, then lets vanilla run the regular `finishUsing` path once. Food, golden apples, drinkable potions, honey bottles and milk use vanilla item logic locally; the client-side stack and food bar respond immediately, with item-defined status effects predicted once and reconciled against server updates. Bow, crossbow, trident, shield, throwable items and chorus fruit are not accelerated; chorus fruit's teleport is server-authoritative.

This is **client prediction**, not server-side consumption or a way to bypass a server's use timer. A multiplayer server still decides whether and when an item is consumed and effects become real. If it rejects the early release or sends a correction, the inventory, health and effects will snap back to server state. Other players and server-side combat calculations do not see predicted effects. Disable this setting if the server rejects early use or you prefer vanilla timing.

## Totems of Undying

Moving a totem into or out of either hand triggers a local refresh and two follow-up checks. The renderer uses the live hand stack rather than lowering an outdated model. The mod never sends extra inventory clicks, changes stack counts or restores a cached slot over a server correction. A local refresh cannot force the server to send an inventory snapshot.

When the local player's activation packet (entity status 35) reaches the game thread, `instantTotems` predicts missing vanilla effects client-side: Regeneration II (45 seconds), Absorption II (5 seconds) and Fire Resistance (40 seconds). It previews half a heart and four absorption hearts on the HUD without writing player health. Vanilla plays the pop sound, particles and animation once. Existing effects are preserved. Server updates supersede the preview; any unconfirmed temporary effects expire after `timeoutTicks`. This does not trigger a totem before server confirmation or automatically equip another one.

## In-game checks

- With latency, place on a valid base. Check for one preview, no hitbox until spawn, and no animation jump. Try an occupied base and a server-denied placement: no permanent preview should remain.
- Hold both buttons and verify that a replacement can appear on the same base without hiding the new entity. If the hit is denied, release attack and verify the original returns after the timeout.
- Check normal stack consumption, unrelated mobs, block mining, and world changes. Disable all switches and compare with vanilla.
- Charge an anchor with glowstone, then ignite it in the Overworld. Verify one explosion sound, no explosion particles, and no predicted explosion on charging or setting a Nether spawn. Repeat with offhand glowstone and with four charges.
- In `VISUAL`, stand next to the anchor and check that the model and selection outline disappear but collision remains until the server removes it. Test a rejected use, two blasts with overlapping craters, water, an obsidian wall and a chunk boundary. Verify surviving terrain returns without a chunk reload.
- Compare `COLLISION`, `FULL` and `OFF` on a private test world, including rejected uses and a dimension change.
- Swap a totem between main hand, offhand and inventory using clicks, number keys and the swap-hands key. Check a rejected swap and a full inventory correction; both hand models and the hotbar should follow the actual stacks.
- Trigger a local totem and then a second one in quick succession. Verify one animation and sound per pop, server health corrections and surviving confirmed buffs. A nearby player's pop should not alter your hearts or effects.
- Try food, a golden apple, a drinkable potion and milk with `instantConsumables` on and off. Check for one local finish, the expected local effects, and eventual inventory/effect correction from a server that rejects early use.
