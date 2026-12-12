package walksy.optimizer;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.IdentityHashMap;
import java.util.Map;

public final class Optimizer {
    public final OptimizerConfig config;
    public final ExplosionRebuilds rebuilds = new ExplosionRebuilds();
    public final AnchorPredictions anchors;
    public final TotemOptimizer totems;
    public final ConsumableOptimizer consumables;
    private final Predictions<BlockPos, EndCrystalEntity> predictions;
    private final Map<Entity, Integer> animationOffsets = new IdentityHashMap<>();
    private ClientWorld world;

    Optimizer(OptimizerConfig config) {
        this.config = config;
        anchors = new AnchorPredictions(config);
        totems = new TotemOptimizer(config);
        consumables = new ConsumableOptimizer(config);
        predictions = new Predictions<>(config.timeoutTicks());
    }

    void tick(MinecraftClient client) {
        rebuilds.tick();
        if (world != client.world || client.player == null || !client.player.isAlive()) {
            world = client.world;
            rebuilds.clear();
            predictions.clear();
            animationOffsets.clear();
        }
        anchors.tick(client);
        predictions.tick();
        predictions.forEachVisual(visual -> visual.endCrystalAge++);
    }

    public boolean pending(BlockPos base) {
        return predictions.pending(base.up());
    }

    public void placed(BlockPos base) {
        if (world == null || (!config.preview() && !config.fastInput())) return;
        BlockPos pos = base.up().toImmutable();
        if (predictions.pending(pos)) return;
        EndCrystalEntity visual = null;
        if (config.preview()) {
            // Never insert the preview into ClientWorld, even with a temporary id.
            visual = new EndCrystalEntity(world, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            visual.setShowBottom(false);
        }
        predictions.place(pos, visual);
    }

    void onSpawn(Entity entity, ClientWorld source) {
        if (source == world && entity instanceof EndCrystalEntity crystal) {
            var visual = predictions.confirm(entity.getBlockPos());
            if (visual != null) {
                // Vanilla starts each crystal at a random phase. Preserve rotation and bob only in rendering.
                animationOffsets.put(crystal, visual.endCrystalAge - crystal.endCrystalAge);
            }
        }
    }

    void onUnload(Entity entity, ClientWorld source) {
        if (entity instanceof EndCrystalEntity crystal) predictions.unload(crystal);
        animationOffsets.remove(entity);
    }

    public int renderAge(EndCrystalEntity crystal) {
        return crystal.endCrystalAge + animationOffsets.getOrDefault(crystal, 0);
    }

    public boolean hidden(Entity entity) {
        return entity instanceof EndCrystalEntity crystal && predictions.hidden(crystal);
    }

    public void attacked(EndCrystalEntity crystal) {
        if (!config.instantBreak() || world == null || crystal.isInvulnerable() || !predictions.hide(crystal)) return;
        explode(crystal.getPos());
    }

    public boolean waitingForExplosion(BlockPos pos) {
        return anchors.pending(pos) || predictions.expectsSound(pos);
    }

    public void ignite(BlockPos pos) {
        if (config.anchorsEnabled() && world != null && !anchors.pending(pos)) {
            anchors.begin(pos);
            explode(Vec3d.ofCenter(pos));
        }
    }

    private void explode(Vec3d pos) {
        // Play directly so our own prediction cannot consume a previous hit's echo.
        MinecraftClient.getInstance().getSoundManager().play(new PositionedSoundInstance(
                SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 4.0F, 0.7F,
                world.random, pos.x, pos.y, pos.z));
        var center = new BlockPos(pos);
        rebuilds.mark(center.getX(), center.getY(), center.getZ());
        predictions.expectSound(center);
    }

    public boolean consumeSound(BlockPos pos) {
        return predictions.consumeSound(pos);
    }

    void render(WorldRenderContext context) {
        if (world != context.world() || context.consumers() == null) return;
        var dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
        Vec3d camera = context.camera().getPos();
        predictions.forEachVisual(crystal -> {
            Vec3d relative = crystal.getPos().subtract(camera);
            dispatcher.render(crystal, relative.x, relative.y, relative.z, 0, context.tickDelta(),
                    context.matrixStack(), context.consumers(), dispatcher.getLight(crystal, context.tickDelta()));
        });
    }
}
