package endiq.turtleoptimizer.anchor;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import endiq.turtleoptimizer.OptimizerConfig;
import endiq.turtleoptimizer.OptimizerFeature;
import endiq.turtleoptimizer.crystal.ClientCrystalManager;
import endiq.turtleoptimizer.world.GhostWorld;

/**
 * Respawn anchor optimizer.
 *
 * <p>1.19.2 already predicts the <em>charge</em> of an anchor client side ({@code charge()} runs on
 * both sides), but it does not predict the <em>explosion</em>: blowing an anchor up leaves the block
 * on screen until the server answers. This class removes it immediately, plays the explosion locally
 * and remembers the position so the server's late effects are swallowed.</p>
 */
public final class AnchorOptimizer {

    private AnchorOptimizer() {
    }

    /**
     * Called once per right click after vanilla answered it. The decision below mirrors
     * {@code RespawnAnchorBlock#onUse} branch for branch, so a prediction is only made when the
     * server is going to explode the block too.
     */
    public static void onUseBlock(LocalPlayer player, ClientLevel world, BlockHitResult hit, InteractionHand hand) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.ANCHOR) || player == null || world == null || hit == null) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = GhostWorld.serverState(world, pos);
        if (!state.is(Blocks.RESPAWN_ANCHOR)) {
            return;
        }

        ItemStack used = player.getItemInHand(hand);
        boolean isChargeItem = used.is(Items.GLOWSTONE);
        // Vanilla hands the interaction to the item when the main hand cannot charge but the off hand
        // could, so nothing happens to the anchor.
        if (hand == InteractionHand.MAIN_HAND && !isChargeItem
                && player.getItemInHand(InteractionHand.OFF_HAND).is(Items.GLOWSTONE)) {
            return;
        }
        int charges = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.RESPAWN_ANCHOR_CHARGES);
        // Charging an anchor is already predicted by vanilla itself.
        if (isChargeItem && charges < 8) {
            return;
        }
        if (charges == 0) {
            return;
        }
        // Nether anchors set the spawn point instead of exploding.
        if (world.dimension() == net.minecraft.world.level.Level.NETHER) {
            return;
        }
        explode(world, pos, state);
    }

    /**
     * Predict the explosion: the anchor is gone right now, the sound plays right now, and the server's
     * confirmation (air block + explosion packet) is swallowed later.
     */
    private static void explode(ClientLevel world, BlockPos pos, BlockState state) {
        GhostWorld.set(world, pos, GhostWorld.air(), pos);
        OptimizerConfig.debug("predicted anchor explosion at {} ({} charges)", pos,
                state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.RESPAWN_ANCHOR_CHARGES));

        Vec3 centre = Vec3.atCenterOf(pos);
        // Sound always, particles rate limited; see ClientCrystalManager#playExplosionEffects.
        ClientCrystalManager.playExplosionEffects(world, centre);
        // The server sends its own explosion packet for this anchor a ping later; drop that effect.
        ClientCrystalManager.expectExplosionAt(centre);
    }
}
