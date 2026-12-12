package endiq.turtleoptimizer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import endiq.turtleoptimizer.mixin.ParticleManagerMixin;
import endiq.turtleoptimizer.anchor.AnchorOptimizer;
import endiq.turtleoptimizer.anchor.BedOptimizer;
import endiq.turtleoptimizer.crystal.ClientCrystalEntity;
import endiq.turtleoptimizer.crystal.ClientCrystalManager;
import endiq.turtleoptimizer.projectile.FireworkOptimizer;
import endiq.turtleoptimizer.projectile.ProjectileManager;
import endiq.turtleoptimizer.totem.TotemOptimizer;
import endiq.turtleoptimizer.world.GhostWorld;
import endiq.turtleoptimizer.world.LocalBlockWriter;

/**
 * Central place every mixin reports to. Keeps the mixins tiny and the prediction logic in one place.
 */
public final class Optimizer {

    private Optimizer() {
    }

    /** Only our own player may trigger a prediction (not other players, not the integrated server). */
    public static boolean isLocalPlayer(Entity entity) {
        return entity != null && entity == MinecraftClient.getInstance().player;
    }

    /** Runs once per client tick. */
    public static void tick() {
        GhostWorld.tick();
        ClientWorld world = MinecraftClient.getInstance().world;
        ClientCrystalManager.tick(world);
        ProjectileManager.tick(world);
        TotemOptimizer.tick();
        FireworkOptimizer.tick();
    }

    /** Client side prediction for a right click on a block, runs after vanilla answered it. */
    public static void onUseBlock(ClientPlayerEntity player, Hand hand, BlockHitResult hit) {
        if (player == null || hit == null) {
            return;
        }
        AnchorOptimizer.onUseBlock(player, player.clientWorld, hit, hand);
        BedOptimizer.onUseBlock(player, player.clientWorld, hit.getBlockPos());
    }

    /**
     * Vanilla {@code EndCrystalItem#useOnBlock} just accepted a placement on this client: spawn the
     * stand-in crystal so the placement is visible immediately.
     */
    public static void onCrystalItemUsed(ItemUsageContext context) {
        if (context == null || context.getWorld() == null || !context.getWorld().isClient()) {
            return;
        }
        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) {
            return;
        }
        ClientCrystalManager.onCrystalPlaced(player, world, context.getBlockPos());
    }

    /** Left click on an entity. Vanilla still sends its attack packet right after this hook. */
    public static void onAttackEntity(ClientPlayerEntity player, Entity target) {
        if (!(target instanceof EndCrystalEntity crystal) || !isLocalPlayer(player)) {
            return;
        }
        ClientCrystalManager.onAttack(player, crystal);
    }

    /** The server spawned an entity; fold it into an existing prediction if it is a crystal. */
    public static void onCrystalSpawnPacket(EntitySpawnS2CPacket packet) {
        if (packet == null || packet.getEntityType() != EntityType.END_CRYSTAL) {
            return;
        }
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return;
        }
        Entity entity = world.getEntityById(packet.getEntityId());
        if (entity instanceof EndCrystalEntity crystal && !(entity instanceof ClientCrystalEntity)) {
            ClientCrystalManager.adoptServerCrystal(crystal);
        }
    }

    /**
     * A server sent explosion. When this client already played it, the duplicate sound and particles
     * are dropped but the effects we still need (knockback and instant block removal) are applied the
     * same way vanilla would have.
     */
    public static boolean handleServerExplosion(ExplosionS2CPacket packet) {
        if (packet == null) {
            return false;
        }
        // NetworkThreadUtils re-runs the whole handler on the main thread, so this hook fires once on
        // the netty thread and once on the render thread. Only the main thread may touch the world.
        MinecraftClient client = MinecraftClient.getInstance();
        if (!client.isOnThread()) {
            return false;
        }
        Vec3d centre = packet.center();
        if (!ClientCrystalManager.isExpectedExplosion(centre)) {
            return false;
        }
        ClientWorld world = client.world;
        ClientPlayerEntity player = client.player;
        if (world == null || player == null) {
            return true;
        }
        // 1.21.4 made the knockback an Optional<Vec3d> field instead of three getters.
        packet.playerKnockback().ifPresent(knockback -> player.setVelocity(player.getVelocity().add(knockback)));

        // Remove the destroyed blocks, but cheaply.
        //
        // Vanilla's own path constructs an Explosion and calls affectWorld(true), which runs a full
        // setBlockState per destroyed block: a lighting check, neighbour updates and a block-entity
        // hook. Because this hook cancels the packet (that is how the duplicate sound and particle
        // burst are suppressed), skipping the block removal entirely would leave the blast standing.
        //
        // So the blocks are still removed here, through LocalBlockWriter, which keeps only the
        // "re-render the section" flag and deliberately does not ask for lighting or neighbour updates.
        // Those were the expensive parts, and they are redundant: the server sends the same blocks again
        // as an ordinary delta chunk update, and that path fixes up lighting at the normal cost.
        // 1.21.4 stopped sending the affected block list in the explosion packet; the server follows
        // it with an ordinary delta chunk update containing exactly those blocks, and that path
        // already clears them at the normal cost. Nothing to do here any more, and nothing lost:
        // the duplicate sound and particle burst - the reasons this hook exists - are still suppressed.
        return true;
    }

    /** A block update is about to be applied, the server's state wins over any prediction. */
    public static void beforeBlockUpdate(BlockPos pos) {
        GhostWorld.reconcile(pos);
    }

    /** The server gave us the real block state for this position. */
    public static void onBlockUpdate(BlockPos pos) {
        if (pos == null) {
            return;
        }
        ClientCrystalManager.onBlockUpdate(MinecraftClient.getInstance().world, pos);
    }

    /**
     * The server destroyed an entity. Projectiles that were still being predicted are dropped so a
     * rejected throw cannot leave a ghost flying forever.
     */
    public static void onEntityDestroyed(int entityId) {
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world == null) {
            return;
        }
        Entity entity = world.getEntityById(entityId);
        if (entity != null) {
            ProjectileManager.onServerProjectileRemoved(entity);
        }
    }

    /** Disconnect or world switch, throw every prediction away. */
    public static void onDisconnect() {
        GhostWorld.reset();
        ClientCrystalManager.reset();
        ProjectileManager.reset(null);
        TotemOptimizer.reset();
        FireworkOptimizer.reset();
        // Clears the decorative-particle count. Without this the budget fills over a long session and
        // stops admitting particles for the rest of it, which is the opposite of what it is for.
        ParticleManagerMixin.turtle$resetBudget();
    }
}
