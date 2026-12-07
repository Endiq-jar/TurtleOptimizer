package endiq.turtleoptimizer.crystal;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * A crystal that only exists on this client. It shows up the instant you place one and is replaced
 * by the server's crystal as soon as that arrives, which makes placing feel like zero ping.
 *
 * <p>It is deliberately dumb: it never ticks, never explodes and never deals damage. All the
 * prediction logic lives in {@link ClientCrystalManager}.</p>
 *
 * <p>It uses the vanilla {@code END_CRYSTAL} type on purpose: {@code EntityRenderDispatcher} picks
 * the renderer from {@code entity.getType()}, so predictions are drawn exactly like real crystals
 * without touching the frozen entity registry.</p>
 */
public class ClientCrystalEntity extends EndCrystal {

    private final BlockPos basePos;

    public ClientCrystalEntity(Level world, double x, double y, double z, BlockPos basePos) {
        super(EntityType.END_CRYSTAL, world);
        this.basePos = basePos.toImmutable();
        this.setShowBottom(false);
        this.setPosition(x, y, z);
    }

    /** The obsidian or bedrock block the crystal floats above. */
    public BlockPos getBasePos() {
        return this.basePos;
    }

    /**
     * Never tick. {@code EndCrystal#tick} creates fire blocks in the end and
     * {@code Entity#tick} touches passengers and movement that a purely visual entity does not need.
     */
    @Override
    public void tick() {
        this.endCrystalAge++;
    }

    /**
     * Remove it from the client world. A predicted entity spawned with
     * {@code ClientLevel#addEntity} must leave through the world's entity manager, otherwise stale
     * lookups stay behind.
     */
    public void removeFromWorld(Level world) {
        if (world instanceof net.minecraft.client.world.ClientLevel clientWorld
                && clientWorld.getEntity(this.getId()) == this) {
            clientWorld.removeEntity(this.getId(), Entity.RemovalReason.DISCARDED);
        } else {
            this.setRemoved(Entity.RemovalReason.DISCARDED);
        }
    }
}
