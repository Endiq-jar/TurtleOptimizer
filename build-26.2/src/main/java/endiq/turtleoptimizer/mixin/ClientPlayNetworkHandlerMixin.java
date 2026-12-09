package endiq.turtleoptimizer.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import endiq.turtleoptimizer.Optimizer;
import endiq.turtleoptimizer.projectile.ProjectileOptimizer;
import endiq.turtleoptimizer.totem.TotemOptimizer;

/**
 * Watches the packets that confirm (or contradict) a prediction: a crystal or projectile this client
 * already drew, an explosion it already played, and projectiles the server destroys.
 */
@Mixin(ClientPacketListener.class)
public abstract class ClientPlayNetworkHandlerMixin {

    /**
     * The server spawned an entity. Crystals are folded into the prediction that already drew them;
     * projectiles likewise, so a pearl thrown locally does not jump backwards when the real one spawns.
     */
    @Inject(method = "handleAddEntity", at = @At("RETURN"))
    private void turtle$onEntitySpawn(ClientboundAddEntityPacket packet, CallbackInfo ci) {
        Optimizer.onCrystalSpawnPacket(packet);
        if (packet == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        Entity entity = client.level.getEntity(packet.getId());
        if (entity != null) {
            ProjectileOptimizer.onServerProjectile(entity);
        }
    }

    /**
     * The server is exploding something this client already exploded a ping ago, so the whole packet
     * is dropped: no second sound, no second particle burst, and no stale block states written over
     * the predictions (the affected blocks are applied directly in {@code handleServerExplosion}).
     */
    @Inject(method = "handleExplosion", at = @At("HEAD"), cancellable = true)
    private void turtle$onExplosion(ClientboundExplodePacket packet, CallbackInfo ci) {
        if (Optimizer.handleServerExplosion(packet)) {
            ci.cancel();
        }
    }

    /**
     * A totem pop this client already played is dropped here: the particles, the chime and the
     * floating item all ran the moment the health packet confirmed the pop, so replaying them a ping
     * later is what makes a totem look like it fired twice.
     */
    @Inject(method = "handleEntityEvent", at = @At("HEAD"), cancellable = true)
    private void turtle$onEntityStatus(ClientboundEntityEventPacket packet, CallbackInfo ci) {
        if (packet == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            return;
        }
        Entity entity = packet.getEntity(client.level);
        if (TotemOptimizer.handleServerTotemStatus(entity, packet.getEventId())) {
            ci.cancel();
        }
    }

    /** A projectile left the world, drop any local copy still waiting to be confirmed. */
    @Inject(method = "handleRemoveEntities", at = @At("HEAD"))
    private void turtle$onEntitiesDestroy(ClientboundRemoveEntitiesPacket packet, CallbackInfo ci) {
        if (packet == null) {
            return;
        }
        packet.getEntityIds().forEach(Optimizer::onEntityDestroyed);
    }
}
