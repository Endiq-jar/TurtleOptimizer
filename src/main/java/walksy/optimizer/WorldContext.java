package walksy.optimizer;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

public final class WorldContext {
    private WorldContext() {}

    public static boolean holdingCrystal(MinecraftClient client) {
        return client.player.getMainHandStack().isOf(Items.END_CRYSTAL)
                || (client.player.getMainHandStack().isEmpty() && client.player.getOffHandStack().isOf(Items.END_CRYSTAL));
    }

    public static BlockPos targetBlock(MinecraftClient client) {
        if (client.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            return hit.getBlockPos();
        }
        return null;
    }

    public static boolean crystalBase(MinecraftClient client, BlockPos pos) {
        if (pos == null || !holdingCrystal(client)) return false;
        var state = client.world.getBlockState(pos);
        return state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK);
    }
}
