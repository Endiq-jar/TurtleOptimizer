package endiq.turtleoptimizer.projectile;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

import endiq.turtleoptimizer.Aggression;
import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Owns the client's projectile predictions.
 *
 * <p>Throw something and the projectile exists and flies immediately. When the server's spawn packet
 * for that same throw arrives, the prediction is dropped and the real entity is pulled forward to the
 * position the prediction had already reached, so the flight continues instead of snapping back to the
 * hand. A prediction that is never confirmed (the server rejected the throw, or we desynced) removes
 * itself.</p>
 */
public final class ProjectileManager {

    /** Two entities further apart than this are not the same throw. */
    private static final double MATCH_DISTANCE_SQ = 64.0D;
    /** Below this delta the server's own position is already good enough to keep. */
    private static final double SNAP_THRESHOLD_SQ = 0.04D;

    private static final Map<Entity, Long> PREDICTIONS = new LinkedHashMap<>();
    /** Where the most recent pearl is going to land, so callers can react before the server answers. */
    private static Vec3 predictedPearlLanding;

    private ProjectileManager() {
    }

    /** Predict a throw of {@code kind} from the player's current look direction. */
    public static void predictThrow(LocalPlayer player, ProjectileKind kind, double speed,
                                    ItemStack stack, double roll) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PROJECTILE) || player == null || kind == null) {
            return;
        }
        Vec3 velocity = ProjectileLaunch.velocity(player, player.getXRot(), player.getYRot(),
                (float) roll, speed);
        predict(player, kind, velocity, stack);
    }

    /** Predict an arrow, bolt or trident launched with an already resolved velocity. */
    public static void predict(LocalPlayer player, ProjectileKind kind, Vec3 velocity,
                               ItemStack stack) {
        predict(player, kind, velocity, stack, false);
    }

    /**
     * As {@link #predict(LocalPlayer, ProjectileKind, Vec3, ItemStack)}, but carries whether the
     * shot is a critical. A fully drawn bow sets {@code setCritical(true)} in vanilla, and the critical
     * arrow renders with its own particle trail and does more damage - drawing it wrong makes the
     * prediction visibly different from the arrow that replaces it.
     */
    public static void predict(LocalPlayer player, ProjectileKind kind, Vec3 velocity,
                               ItemStack stack, boolean critical) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.PROJECTILE) || player == null || kind == null || velocity == null) {
            return;
        }
        ClientLevel world = (ClientLevel) player.level();
        if (world == null || PREDICTIONS.size() >= Aggression.maxLiveProjectiles()) {
            return;
        }
        Vec3 position = ProjectileLaunch.spawnPosition(player);
        Entity prediction = switch (kind) {
            case ARROW, CROSSBOW_ARROW -> {
                ClientArrowProjectile arrow = new ClientArrowProjectile(kind, world, position, velocity);
                if (critical) {
                    arrow.setCritArrow(true);
                }
                yield arrow;
            }
            case TRIDENT -> new ClientTridentProjectile(kind, world, position, velocity, stack);
            default -> new ClientItemProjectile(kind, world, position, velocity, stack);
        };
        // Before PREDICTIONS.put: the map is keyed by the entity, so put() hashes it, and hashCode()
        // reads the id. Assigning it afterwards means the map is built with an entity that has none.
        prediction.setId(assignPredictedId(world));
        PREDICTIONS.put(prediction, System.currentTimeMillis() + Aggression.projectileLifetimeMillis());
        world.addEntity(prediction);
        if (kind == ProjectileKind.ENDER_PEARL) {
            predictedPearlLanding = ProjectilePredictor.predictPearlDestination(world, position, velocity);
            OptimizerConfig.debug("predicted pearl landing at {}", predictedPearlLanding);
        }
        OptimizerConfig.debug("predicted {} heading {}", kind.name().toLowerCase(), velocity);
    }

    /**
     * The server spawned a projectile. The client already ticked its copy forward, so the real entity
     * keeps its position and the prediction simply disappears; nothing is drawn twice.
     */
    public static void adoptServerProjectile(Entity serverProjectile) {
        if (serverProjectile == null || PREDICTIONS.isEmpty()) {
            return;
        }
        EntityType<?> type = serverProjectile.getType();
        Entity best = null;
        double bestDistance = MATCH_DISTANCE_SQ;
        for (Map.Entry<Entity, Long> entry : PREDICTIONS.entrySet()) {
            Entity prediction = entry.getKey();
            if (kindOf(prediction) == null || kindOf(prediction).type() != type) {
                continue;
            }
            double distance = prediction.distanceToSqr(serverProjectile);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = prediction;
            }
        }
        if (best == null) {
            return;
        }
        // Pull the real projectile onto the prediction so the swap is invisible instead of a snap back.
        if (best.distanceToSqr(serverProjectile.position()) > SNAP_THRESHOLD_SQ) {
            serverProjectile.setPos(best.getX(), best.getY(), best.getZ());
            serverProjectile.setDeltaMovement(best.getDeltaMovement());
        }
        PREDICTIONS.remove(best);
        best.discard();
        OptimizerConfig.debug("server {} replaced its prediction", type);
    }

    /** Called every client tick. */
    public static void tick(ClientLevel world) {
        if (PREDICTIONS.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        ArrayList<Entity> stale = new ArrayList<>();
        for (Map.Entry<Entity, Long> entry : PREDICTIONS.entrySet()) {
            Entity prediction = entry.getKey();
            if (prediction.isRemoved() || entry.getValue() < now) {
                stale.add(prediction);
            }
        }
        for (Entity prediction : stale) {
            PREDICTIONS.remove(prediction);
            discard(prediction, world);
        }
    }

    public static void reset(ClientLevel world) {
        for (Entity prediction : new ArrayList<>(PREDICTIONS.keySet())) {
            PREDICTIONS.remove(prediction);
            discard(prediction, world);
        }
        PREDICTIONS.clear();
    }

    public static int predictedCount() {
        return PREDICTIONS.size();
    }

    /**
     * The server removed one of its projectiles; drop any prediction that was still waiting for it so
     * it cannot linger.
     */
    public static void onServerProjectileRemoved(Entity serverProjectile) {
        if (serverProjectile == null || PREDICTIONS.isEmpty()) {
            return;
        }
        EntityType<?> type = serverProjectile.getType();
        ArrayList<Entity> matches = new ArrayList<>();
        for (Entity prediction : PREDICTIONS.keySet()) {
            ProjectileKind kind = kindOf(prediction);
            if (kind != null && kind.type() == type
                    && prediction.distanceToSqr(serverProjectile) <= MATCH_DISTANCE_SQ) {
                matches.add(prediction);
            }
        }
        for (Entity prediction : matches) {
            PREDICTIONS.remove(prediction);
            discard(prediction, null);
        }
    }

    /**
     * Where the last thrown pearl is going to land if it keeps flying unobstructed, or {@code null}
     * once it has landed or no pearl is in flight.
     */
    public static Vec3 predictedPearlLanding() {
        return predictedPearlLanding;
    }

    /** The arrow item to draw a predicted arrow with. */
    public static ItemStack arrowStack(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() == Items.ARROW || main.getItem() == Items.SPECTRAL_ARROW || main.getItem() == Items.TIPPED_ARROW) {
            ItemStack arrow = main.copy();
            arrow.setCount(1);
            return arrow;
        }
        return new ItemStack(Items.ARROW);
    }

    /** The client instance, kept out of call sites for readability. */
    public static ClientLevel world() {
        return Minecraft.getInstance().level;
    }

    private static ProjectileKind kindOf(Entity prediction) {
        if (prediction instanceof AbstractPredictedProjectile abstractPrediction) {
            return abstractPrediction.getKind();
        }
        if (prediction instanceof ClientArrowProjectile arrow) {
            return arrow.getKind();
        }
        if (prediction instanceof ClientTridentProjectile trident) {
            return trident.getKind();
        }
        return null;
    }

    private static void discard(Entity prediction, ClientLevel world) {
        if (world != null && world.getEntity(prediction.getId()) == prediction) {
            world.removeEntity(prediction.getId(), Entity.RemovalReason.DISCARDED);
        } else {
            prediction.setRemoved(Entity.RemovalReason.DISCARDED);
        }
    }

    /**
     * Gives a predicted entity an id before it enters the level.
     *
     * <p>{@code ClientLevel.addEntity} calls {@code getId()}, and {@code Entity.getId()} throws
     * {@code IllegalStateException: Tried to access entity ID before ID assignment} when the entity was
     * never given one. Entities spawned from a server packet get their id from the packet; one built
     * locally has to be given one first.</p>
     *
     * <p>Negative ids keep these clear of anything vanilla allocates, and the level is asked whether the
     * candidate is already taken so a long session cannot collide with itself.</p>
     */
    private static int assignPredictedId(Level world) {
        int candidate = -2_000_000_000;
        while (world instanceof net.minecraft.client.multiplayer.ClientLevel clientLevel
                && clientLevel.getEntity(candidate) != null && candidate < -1) {
            candidate++;
        }
        return candidate;
    }
}
