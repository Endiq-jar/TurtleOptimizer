package endiq.turtleoptimizer.projectile;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

/**
 * Shared flight code for every predicted projectile.
 *
 * <p>The integration is copied from {@code ThrowableProjectile#tick}: move by the current velocity, then apply
 * drag and gravity. Doing it in exactly that order is what keeps a prediction and the server's entity at
 * the same place after the same number of ticks, so the hand-over from prediction to real projectile is
 * invisible.</p>
 */
public abstract class AbstractPredictedProjectile extends Projectile {

    /** Ticks per second the server simulates at; used to turn tick budgets into wall clock time. */
    private static final double TICKS_PER_SECOND = 20.0D;
    /** Hard cap so a projectile flying in a straight line cannot live forever. */
    private static final int MAX_AGE = 200;
    /** Fraction of the expected flight time we allow before dropping an unconfirmed prediction. */
    private static final double DESYNC_TOLERANCE = 0.35D;

    private final ProjectileKind kind;
    private final Vec3 origin;
    private final double initialSpeed;
    private final long createdMillis;
    protected int predictionAge;

    protected AbstractPredictedProjectile(ProjectileKind kind, Level world, Vec3 position, Vec3 velocity) {
        // The vanilla type is deliberate: EntityRenderDispatcher picks the renderer from getType(), so
        // a prediction using its real type is drawn exactly like the projectile it stands in for.
        super(kind.type(), world);
        this.kind = kind;
        this.origin = position;
        this.initialSpeed = velocity.length();
        this.createdMillis = System.currentTimeMillis();
        this.setPos(position.x, position.y, position.z);
        this.setDeltaMovement(velocity);
        this.faceVelocity(velocity);
    }

    public final ProjectileKind getKind() {
        return this.kind;
    }

    public final Vec3 getOrigin() {
        return this.origin;
    }

    /**
     * The item this prediction is drawn with. Not marked {@code @Override}: {@code Projectile} does
     * not declare it, only {@code ItemSupplier} does, and only the item projectile implements that.
     */
    public abstract net.minecraft.world.item.ItemStack getItem();

    /**
     * {@code Projectile} never implements this, so every concrete projectile subclass in vanilla
     * has to. Predictions track nothing in the data tracker.
     */
    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
    }

    /** Predictions never need to round-trip through NBT. */
    @Override
    protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag nbt) {
    }

    @Override
    protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag nbt) {
    }

    /**
     * Predictions are never sent to anyone, but the method is abstract on {@code Entity}, so return a
     * plain spawn packet built from this entity's own state.
     */
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> createSpawnPacket(
            net.minecraft.server.level.ServerEntity tracker) {
        return new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(this, tracker);
    }

    @Override
    public void tick() {
        this.predictionAge++;
        if (this.predictionAge > MAX_AGE) {
            this.discard();
            return;
        }

        Vec3 velocity = this.getDeltaMovement();
        double nextX = this.getX() + velocity.x;
        double nextY = this.getY() + velocity.y;
        double nextZ = this.getZ() + velocity.z;

        velocity = velocity.multiply(this.kind.drag(), this.kind.drag(), this.kind.drag());
        if (!this.isNoGravity()) {
            velocity = new Vec3(velocity.x, velocity.y - this.kind.gravity(), velocity.z);
        }
        this.setDeltaMovement(velocity);

        if (nextY < this.level().getMinY() - 16) {
            this.discard();
            return;
        }
        this.setPos(nextX, nextY, nextZ);
        this.faceVelocity(velocity);
    }

    /** How much wall clock time this prediction is still allowed to wait for the server. */
    public long remainingMillis() {
        double flightTicks = this.initialSpeed / Math.max(0.05D, this.kind.gravity()) * DESYNC_TOLERANCE + 20.0D;
        long elapsed = System.currentTimeMillis() - this.createdMillis;
        return Math.max(0L, (long) (flightTicks / TICKS_PER_SECOND * 1000.0D) - elapsed);
    }

    private void faceVelocity(Vec3 velocity) {
        double horizontal = velocity.horizontalDistance();
        float yaw = (float) (Mth.atan2(velocity.x, velocity.z) * 180.0F / (float) Math.PI);
        float pitch = (float) (Mth.atan2(velocity.y, horizontal) * 180.0F / (float) Math.PI);
        this.setYRot(yaw);
        this.setXRot(pitch);
        this.yRotO = yaw;
        this.xRotO = pitch;
    }
}
