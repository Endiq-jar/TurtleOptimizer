package endiq.turtleoptimizer.anchor;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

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
    public static void onUseBlock(ClientPlayerEntity player, ClientWorld world, BlockHitResult hit, Hand hand) {
        if (!OptimizerConfig.isEnabled(OptimizerFeature.ANCHOR) || player == null || world == null || hit == null) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = GhostWorld.serverState(world, pos);
        if (!state.isOf(Blocks.RESPAWN_ANCHOR)) {
            return;
        }

        ItemStack used = player.getStackInHand(hand);
        boolean isChargeItem = used.isOf(Items.GLOWSTONE);
        // Vanilla hands the interaction to the item when the main hand cannot charge but the off hand
        // could, so nothing happens to the anchor.
        if (hand == Hand.MAIN_HAND && !isChargeItem
                && player.getStackInHand(Hand.OFF_HAND).isOf(Items.GLOWSTONE)) {
            return;
        }
        int charges = state.get(RespawnAnchorBlock.CHARGES);
        // Charging an anchor is already predicted by vanilla itself.
        if (isChargeItem && charges < RespawnAnchorBlock.MAX_CHARGES) {
            return;
        }
        if (charges == 0) {
            return;
        }
        // Nether anchors set the spawn point instead of exploding.
        if (RespawnAnchorBlock.isNether(world)) {
            return;
        }
        explode(world, pos, state);
    }

    /**
     * Predict the explosion: the anchor is gone right now, the sound plays right now, and the server's
     * confirmation (air block + explosion packet) is swallowed later.
     */
    private static void explode(ClientWorld world, BlockPos pos, BlockState state) {
        GhostWorld.set(world, pos, GhostWorld.air(), pos);
        OptimizerConfig.debug("predicted anchor explosion at {} ({} charges)", pos,
                state.get(RespawnAnchorBlock.CHARGES));

        Vec3d centre = Vec3d.ofCenter(pos);
        world.playSound(null, centre.x, centre.y, centre.z, SoundEvents.ENTITY_GENERIC_EXPLODE,
                SoundCategory.BLOCKS, 4.0F,
                (1.0F + (world.random.nextFloat() - world.random.nextFloat()) * 0.2F) * 0.7F);
        world.addParticle(ParticleTypes.EXPLOSION_EMITTER, centre.x, centre.y, centre.z, 1.0D, 0.0D, 0.0D);
        // The server sends its own explosion packet for this anchor a ping later; drop that effect.
        ClientCrystalManager.expectExplosionAt(centre);
    }
}
