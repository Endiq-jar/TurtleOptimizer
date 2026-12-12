package endiq.turtleoptimizer.crystal;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import endiq.turtleoptimizer.Aggression;
import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;
import endiq.turtleoptimizer.world.GhostWorld;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Client side crystals.
 *
 * <p><b>Placing:</b> vanilla refuses to create the crystal entity on the client, so you see nothing
 * until the server's spawn packet arrives a whole ping later. Here the crystal exists immediately;
 * when the real one arrives it inherits the prediction's animation age and the stand-in disappears,
 * so the swap is invisible.</p>
 *
 * <p><b>Breaking:</b> the crystal is removed and the explosion is played locally the moment you
 * click, and vanilla still sends the attack packet. The server's late explosion packet is swallowed
 * so you do not hear it twice.</p>
 */
public final class ClientCrystalManager {

    /** How long a predicted explosion suppresses the server's delayed effect. */
    /** Placing a crystal is only predicted for blocks you could actually reach. */
    private static final double MAX_PLACE_DISTANCE_SQ = 36.0D;
    /** Crystal explosions are a 12x12x12 box, we only need to recognise the centre. */
    private static final double EXPLOSION_MATCH_RADIUS_SQ = 4.0D;
    /**
     * The emitter particle is registered with {@code alwaysSpawn = true}, so it ignores the client's
     * particle limit and each one costs 48 large explosion particles over its life. In crystal PvP you
     * can break several per second, so the predictions are throttled to this many milliseconds apart.
     * The sound is never throttled; only the visual is, because that is the part that costs frames.
     */
    private static long lastParticleMillis;

    private static final Map<BlockPos, ClientCrystalEntity> CRYSTALS = new LinkedHashMap<>();
    /** Explosion positions whose sound and particles this client already played. */
    private static final Map<Vec3d, Long> EXPECTED_EXPLOSIONS = new LinkedHashMap<>();

    private ClientCrystalManager() {
    }

    /** Called when the client placed a crystal through vanilla's item logic. */
    public static void onCrystalPlaced(ClientPlayerEntity player, ClientWorld world, BlockPos base) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.CRYSTAL) || player == null || world == null || base == null) {
            return;
        }
        if (!isBase(world, base)) {
            return;
        }
        Vec3d centre = Vec3d.ofCenter(base);
        if (player.squaredDistanceTo(centre) > MAX_PLACE_DISTANCE_SQ) {
            return;
        }
        if (!isSpawnPositionClear(world, base)) {
            return;
        }
        ClientCrystalEntity existing = CRYSTALS.get(base);
        if (existing != null && !existing.isRemoved()) {
            return;
        }

        ClientCrystalEntity crystal = new ClientCrystalEntity(world, centre.x, centre.y + 0.5D, centre.z, base);
        // Assigned before the entity is stored or added anywhere: Entity.hashCode() reads the id.
        crystal.setId(assignPredictedId(world));
        CRYSTALS.put(base, crystal);
        world.addEntity(crystal);
        OptimizerConfig.debug("predicted crystal at {}", base);
    }

    /**
     * The server spawned a real crystal. If it is one we predicted, copy the animation so the swap is
     * invisible. If we already broke it, hide the late spawn.
     */
    public static void adoptServerCrystal(EndCrystalEntity serverCrystal) {
        if (serverCrystal == null || !OptimizerConfig.isEnabled(OptimizerFeature.CRYSTAL) || serverCrystal.getWorld().isClient == false) {
            return;
        }
        BlockPos base = baseOf(serverCrystal.getX(), serverCrystal.getY(), serverCrystal.getZ());
        if (base == null) {
            return;
        }
        purgeExpiredExplosions();

        ClientCrystalEntity predicted = CRYSTALS.remove(base);
        if (predicted != null) {
            // Keep the spin/float animation continuous across the swap.
            serverCrystal.endCrystalAge = predicted.endCrystalAge;
            predicted.discard();
            OptimizerConfig.debug("server crystal replaced the prediction at {}", base);
            return;
        }

        // A crystal we never predicted that appears exactly where we just exploded one means the
        // server is simply behind; do not let it pop back in.
        if (isExpectedExplosion(serverCrystal.getPos())) {
            serverCrystal.setRemoved(Entity.RemovalReason.DISCARDED);
            OptimizerConfig.debug("hid the server's late crystal at {}", base);
        }
    }

    /** Client attack prediction: the crystal is gone and has exploded before the server knows. */
    public static void onAttack(ClientPlayerEntity player, EndCrystalEntity target) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.CRYSTAL) || player == null || target == null || target.isRemoved()) {
            return;
        }
        if (!(target.getWorld() instanceof ClientWorld clientWorld)) {
            return;
        }
        if (target instanceof ClientCrystalEntity) {
            // Nothing but a prediction: just drop it. removeFromWorld() is a helper on the prediction
            // class, so it has to be called on the narrowed type, not on the EndCrystalEntity parameter.
            ClientCrystalEntity predicted = (ClientCrystalEntity) target;
            BlockPos base = predicted.getBasePos();
            CRYSTALS.remove(base);
            predicted.removeFromWorld(clientWorld);
            OptimizerConfig.debug("dropped predicted crystal at {}", base);
            return;
        }

        BlockPos base = baseOf(target.getX(), target.getY(), target.getZ());
        if (base != null) {
            ClientCrystalEntity predicted = CRYSTALS.remove(base);
            if (predicted != null) {
                predicted.removeFromWorld(clientWorld);
            }
        }
        Vec3d centre = target.getPos();
        clientWorld.removeEntity(target.getId(), Entity.RemovalReason.KILLED);
        playExplosion(clientWorld, centre);
        OptimizerConfig.debug("predicted crystal break at {}", base);
    }

    /** Play the crystal explosion locally and remember it for the server's copy. */
    private static void playExplosion(ClientWorld world, Vec3d centre) {
        expectExplosionAt(centre);
        playExplosionEffects(world, centre);
    }

    /**
     * Play the blast the way vanilla does, but rate limit the part that costs frames.
     *
     * <p>The sound is cheap and positional, so it always plays. The emitter particle is the expensive
     * one: it is exempt from the particle limit and spawns 48 large particles, so breaking crystals in
     * quick succession could otherwise stack several emitters and visibly hitch.</p>
     */
    public static void playExplosionEffects(ClientWorld world, Vec3d centre) {
        if (world == null || centre == null) {
            return;
        }
        world.playSound(null, centre.x, centre.y, centre.z, SoundEvents.ENTITY_GENERIC_EXPLODE,
                SoundCategory.BLOCKS, 4.0F,
                (1.0F + (world.random.nextFloat() - world.random.nextFloat()) * 0.2F) * 0.7F);
        long now = System.currentTimeMillis();
        if (now - lastParticleMillis < Aggression.blastParticleIntervalMillis()) {
            return;
        }
        lastParticleMillis = now;
        world.addParticle(ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y, centre.z, 1.0D, 0.0D, 0.0D);
    }

    /** This client exploded something here, swallow the server's copy of that explosion. */
    public static void expectExplosionAt(Vec3d centre) {
        if (centre != null) {
            EXPECTED_EXPLOSIONS.put(centre, System.currentTimeMillis() + Aggression.explosionMemoryMillis());
        }
    }

    /**
     * Called before a server sent explosion is turned into an effect. Returns {@code true} when this
     * client already played that explosion.
     */
    public static boolean isExpectedExplosion(Vec3d position) {
        if (position == null) {
            return false;
        }
        // Deliberately NOT gated on the crystal optimizer. Anchors and beds register their explosions
        // here too, so checking CRYSTAL meant that with crystals switched off every anchor blast played
        // its particles twice - once locally, once from the server - which is exactly the stutter this
        // class exists to remove.
        // Fast path first: this runs for every explosion packet in the world, including other players'
        // blasts, so the common case (nothing predicted) must not touch the map at all.
        if (EXPECTED_EXPLOSIONS.isEmpty()) {
            return false;
        }
        purgeExpiredExplosions();
        Iterator<Map.Entry<Vec3d, Long>> iterator = EXPECTED_EXPLOSIONS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Vec3d, Long> entry = iterator.next();
            if (entry.getKey().squaredDistanceTo(position) <= EXPLOSION_MATCH_RADIUS_SQ) {
                iterator.remove();
                OptimizerConfig.debug("swallowed the server explosion at {}", position);
                return true;
            }
        }
        return false;
    }

    /**
     * The server sent a block update. If it confirms or contradicts a predicted crystal, the server
     * state wins.
     */
    public static void onBlockUpdate(ClientWorld world, BlockPos pos) {
        if (world == null || pos == null) {
            return;
        }
        ClientCrystalEntity predicted = CRYSTALS.get(pos);
        if (predicted != null && !isBase(world, pos)) {
            CRYSTALS.remove(pos);
            predicted.removeFromWorld(world);
        }
    }

    /** Called when the client receives a crystal spawn packet. */
    public static void onServerCrystalSpawn(World world, Entity entity) {
        if (entity instanceof EndCrystalEntity crystal && !(entity instanceof ClientCrystalEntity)) {
            adoptServerCrystal(crystal);
        }
    }

    /** Runs every client tick so predictions cannot pile up or outlive their block. */
    public static void tick(ClientWorld world) {
        if (EXPECTED_EXPLOSIONS.isEmpty() && CRYSTALS.isEmpty() && world != null) {
            // Nothing predicted: do not touch the world or the maps this tick.
            return;
        }
        purgeExpiredExplosions();
        if (world == null) {
            CRYSTALS.clear();
            EXPECTED_EXPLOSIONS.clear();
            return;
        }
        ArrayList<BlockPos> stale = new ArrayList<>();
        for (Map.Entry<BlockPos, ClientCrystalEntity> entry : CRYSTALS.entrySet()) {
            ClientCrystalEntity crystal = entry.getValue();
            if (crystal.isRemoved() || !isBase(world, entry.getKey())) {
                stale.add(entry.getKey());
            }
        }
        for (BlockPos base : stale) {
            ClientCrystalEntity crystal = CRYSTALS.remove(base);
            if (crystal != null) {
                crystal.removeFromWorld(world);
            }
        }
    }

    /** Called when the client disconnects or the world changes. */
    public static void reset() {
        ClientWorld world = MinecraftClient.getInstance().world;
        for (ClientCrystalEntity crystal : new ArrayList<>(CRYSTALS.values())) {
            crystal.removeFromWorld(world);
        }
        CRYSTALS.clear();
        EXPECTED_EXPLOSIONS.clear();
    }

    public static int predictedCount() {
        return CRYSTALS.size();
    }

    private static void purgeExpiredExplosions() {
        if (EXPECTED_EXPLOSIONS.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        EXPECTED_EXPLOSIONS.entrySet().removeIf(entry -> entry.getValue() < now);
    }

    private static boolean isBase(ClientWorld world, BlockPos pos) {
        BlockState real = GhostWorld.serverState(world, pos);
        return real.isOf(Blocks.OBSIDIAN) || real.isOf(Blocks.BEDROCK);
    }

    /**
     * Vanilla refuses to place a crystal when the block above the base is not air or when something
     * occupies the two blocks above it. Predicted crystals are ignored.
     */
    public static boolean isSpawnPositionClear(ClientWorld world, BlockPos base) {
        BlockPos up = base.up();
        if (!GhostWorld.serverState(world, up).isAir()) {
            return false;
        }
        Box box = new Box(up.getX(), up.getY(), up.getZ(),
                up.getX() + 1.0D, up.getY() + 2.0D, up.getZ() + 1.0D);
        for (Entity entity : world.getOtherEntities(null, box)) {
            if (!(entity instanceof ClientCrystalEntity)) {
                return false;
            }
        }
        return true;
    }

    /** The block a crystal floats above. */
    private static BlockPos baseOf(double x, double y, double z) {
        return new BlockPos((int) Math.floor(x), (int) Math.floor(y) - 1, (int) Math.floor(z));
    }

    /**
     * Gives a predicted entity an id before it enters the world.
     *
     * <p>{@code addEntity} calls {@code getId()}, and {@code Entity.getId()} throws
     * {@code IllegalStateException: Tried to access entity ID before ID assignment} when the entity was
     * never given one. Entities that arrive from a server packet carry their id; one built locally has
     * to be given one first.</p>
     *
     * <p>Negative ids keep these clear of anything the game allocates, and the world is asked whether a
     * candidate is already taken so a long session cannot collide with itself.</p>
     */
    private static int assignPredictedId(World world) {
        int candidate = -2_000_000_000;
        while (world instanceof net.minecraft.client.world.ClientWorld clientLevel
                && clientLevel.getEntityById(candidate) != null && candidate < -1) {
            candidate++;
        }
        return candidate;
    }
}
