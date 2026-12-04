package endiq.turtleoptimizer.anchor;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.enums.BedPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;
import endiq.turtleoptimizer.crystal.ClientCrystalManager;
import endiq.turtleoptimizer.world.GhostWorld;

/**
 * Bed optimizer: a bed in the nether or the end explodes the moment you click it.
 *
 * <p>The anchor optimizer covers respawn anchors; this is the same problem for beds. Vanilla blocks a
 * bed from being used at all in a dimension where it would explode, and the explosion itself is server
 * only, so the bed sits there for a ping after you click it.</p>
 *
 * <p>Adopted from the HCsCR mod's bed handling: both halves are removed (a bed is two blocks, and
 * leaving one behind leaves a floating half), the blast is played locally, and the position is
 * remembered so the server's own explosion packet is not replayed on top of it.</p>
 */
public final class BedOptimizer {

    private BedOptimizer() {
    }

    /**
     * Called after a right click on a block. Explodes the bed locally when the dimension is one where
     * beds detonate.
     */
    public static void onUseBlock(ClientPlayerEntity player, ClientWorld world, BlockPos pos) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.ANCHOR) || player == null || world == null || pos == null) {
            return;
        }
        // Beds only explode where the dimension disallows sleeping. The check is the same property the
        // server uses, so a custom dimension that permits beds is correctly left alone.
        if (world.getDimension().bedWorks()) {
            return;
        }
        BlockState state = GhostWorld.serverState(world, pos);
        if (!(state.getBlock() instanceof BedBlock)) {
            return;
        }
        explode(world, pos, state);
    }

    /**
     * Remove both halves, play the blast, and remember it so the server's late explosion packet is
     * swallowed rather than replayed.
     */
    private static void explode(ClientWorld world, BlockPos pos, BlockState state) {
        Direction facing = state.get(Properties.HORIZONTAL_FACING);
        BlockPos other = pos.offset(state.get(BedBlock.PART) == BedPart.HEAD
                ? facing.getOpposite()
                : facing);

        GhostWorld.set(world, pos, GhostWorld.air(), pos);
        BlockClips.addClip(pos);
        if (world.getBlockState(other).getBlock() instanceof BedBlock) {
            GhostWorld.set(world, other, GhostWorld.air(), other);
            BlockClips.addClip(other);
        }

        Vec3d centre = Vec3d.ofCenter(pos);
        world.playSound(null, centre.x, centre.y, centre.z, SoundEvents.ENTITY_GENERIC_EXPLODE,
                SoundCategory.BLOCKS, 4.0F,
                (1.0F + (world.random.nextFloat() - world.random.nextFloat()) * 0.2F) * 0.7F);
        world.addParticle(ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y, centre.z, 1.0D, 0.0D, 0.0D);

        ClientCrystalManager.expectExplosionAt(centre);
        OptimizerConfig.debug("predicted bed explosion at {} (other half {})", pos, other);
    }
}
