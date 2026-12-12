package endiq.turtleoptimizer.anchor;

import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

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
    public static void onUseBlock(LocalPlayer player, ClientLevel world, BlockPos pos) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.ANCHOR) || player == null || world == null || pos == null) {
            return;
        }
        // Beds only explode where the dimension disallows sleeping. The check is the same property the
        // server uses, so a custom dimension that permits beds is correctly left alone.
        if (!world.dimensionType().hasCeiling()) {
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
    private static void explode(ClientLevel world, BlockPos pos, BlockState state) {
        net.minecraft.core.Direction facing = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING);
        net.minecraft.world.level.block.state.properties.BedPart part =
                state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.BED_PART);
        net.minecraft.core.Direction away = part == net.minecraft.world.level.block.state.properties.BedPart.HEAD
                ? facing.getOpposite()
                : facing;
        BlockPos other = pos.relative(away);

        // Both halves are set to air, which already removes their collision; a clip on top would only
        // add map traffic for a block that no longer exists.
        GhostWorld.set(world, pos, GhostWorld.air(), pos);
        if (world.getBlockState(other).getBlock() instanceof BedBlock) {
            GhostWorld.set(world, other, GhostWorld.air(), other);
        }

        Vec3 centre = Vec3.atCenterOf(pos);
        // Sound always, particles rate limited; see ClientCrystalManager#playExplosionEffects.
        ClientCrystalManager.playExplosionEffects(world, centre);

        ClientCrystalManager.expectExplosionAt(centre);
        OptimizerConfig.debug("predicted bed explosion at {} (other half {})", pos, other);
    }
}
