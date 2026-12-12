package endiq.turtleoptimizer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import endiq.turtleoptimizer.mixin.ParticleEngineMixin;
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

    /**
     * 26.2 removed the static {@code EntityType} constants, so the end crystal type is resolved from
     * the entity registry by id. That returns the same singleton an entity's {@code getType()} returns,
     * so the identity comparison in {@link #onCrystalSpawnPacket} still holds.
     */
    private static final EntityType<?> END_CRYSTAL =
            BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("end_crystal"));


    private Optimizer() {
    }

    /** Only our own player may trigger a prediction (not other players, not the integrated server). */
    public static boolean isLocalPlayer(Entity entity) {
        return entity != null && entity == Minecraft.getInstance().player;
    }

    /** Runs once per client tick. */
    public static void tick() {
        GhostWorld.tick();
        ClientLevel world = Minecraft.getInstance().level;
        ClientCrystalManager.tick(world);
        ProjectileManager.tick(world);
        TotemOptimizer.tick();
        FireworkOptimizer.tick();
    }

    /** Client side prediction for a right click on a block, runs after vanilla answered it. */
    public static void onUseBlock(LocalPlayer player, InteractionHand hand, BlockHitResult hit) {
        if (player == null || hit == null) {
            return;
        }
        // player.level() is declared as Level; these predictors need the client world.
        if (!(player.level() instanceof ClientLevel clientWorld)) {
            return;
        }
        AnchorOptimizer.onUseBlock(player, clientWorld, hit, hand);
        BedOptimizer.onUseBlock(player, clientWorld, hit.getBlockPos());
    }

    /**
     * Vanilla {@code EndCrystalItem#useOnBlock} just accepted a placement on this client: spawn the
     * stand-in crystal so the placement is visible immediately.
     */
    public static void onCrystalItemUsed(UseOnContext context) {
        if (context == null || context.getLevel() == null || !context.getLevel().isClientSide()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        ClientLevel world = client.level;
        if (player == null || world == null) {
            return;
        }
        ClientCrystalManager.onCrystalPlaced(player, world, context.getClickedPos());
    }

    /** Left click on an entity. Vanilla still sends its attack packet right after this hook. */
    public static void onAttackEntity(LocalPlayer player, Entity target) {
        if (!(target instanceof EndCrystal crystal) || !isLocalPlayer(player)) {
            return;
        }
        ClientCrystalManager.onAttack(player, crystal);
    }

    /** The server spawned an entity; fold it into an existing prediction if it is a crystal. */
    public static void onCrystalSpawnPacket(ClientboundAddEntityPacket packet) {
        if (packet == null || packet.getType() != END_CRYSTAL) {
            return;
        }
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) {
            return;
        }
        Entity entity = world.getEntity(packet.getId());
        if (entity instanceof EndCrystal crystal && !(entity instanceof ClientCrystalEntity)) {
            ClientCrystalManager.adoptServerCrystal(crystal);
        }
    }

    /**
     * A server sent explosion. When this client already played it, the duplicate sound and particles
     * are dropped but the effects we still need (knockback and instant block removal) are applied the
     * same way vanilla would have.
     */
    public static boolean handleServerExplosion(ClientboundExplodePacket packet) {
        if (packet == null) {
            return false;
        }
        // NetworkThreadUtils re-runs the whole handler on the main thread, so this hook fires once on
        // the netty thread and once on the render thread. Only the main thread may touch the world.
        Minecraft client = Minecraft.getInstance();
        if (!client.isSameThread()) {
            return false;
        }
        Vec3 centre = packet.center();
        if (!ClientCrystalManager.isExpectedExplosion(centre)) {
            return false;
        }
        ClientLevel world = client.level;
        LocalPlayer player = client.player;
        if (world == null || player == null) {
            return true;
        }
        // 26.2 exposes the knockback as an Optional<Vec3>: a knockback-less explosion is legal.
        packet.playerKnockback().ifPresent(knockback ->
                player.setDeltaMovement(player.getDeltaMovement().add(knockback)));

        // Remove the destroyed blocks, but cheaply.
        //
        // Vanilla's own path constructs an Explosion and calls affectWorld(true), which runs a full
        // setBlockAndUpdate per destroyed block: a lighting check, neighbour updates and a block-entity
        // hook. Because this hook cancels the packet (that is how the duplicate sound and particle
        // burst are suppressed), skipping the block removal entirely would leave the blast standing.
        //
        // So the blocks are still removed here, through LocalBlockWriter, which keeps only the
        // "re-render the section" flag and deliberately does not ask for lighting or neighbour updates.
        // Those were the expensive parts, and they are redundant: the server sends the same blocks again
        // as an ordinary delta chunk update, and that path fixes up lighting at the normal cost.
        // 26.2's explosion packet no longer carries a block list at all, so there is nothing to remove
        // here. The blast's blocks arrive in the delta chunk update the server sends right after, which
        // is the same path the note above already relies on for lighting.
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
        ClientCrystalManager.onBlockUpdate(Minecraft.getInstance().level, pos);
    }

    /**
     * The server destroyed an entity. Projectiles that were still being predicted are dropped so a
     * rejected throw cannot leave a ghost flying forever.
     */
    public static void onEntityDestroyed(int entityId) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) {
            return;
        }
        Entity entity = world.getEntity(entityId);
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
        ParticleEngineMixin.turtle$resetBudget();
    }
}
