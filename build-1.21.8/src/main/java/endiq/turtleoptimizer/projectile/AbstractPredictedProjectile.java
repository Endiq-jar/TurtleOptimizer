package endiq.turtleoptimizer.projectile;

import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Shared flight code for every predicted projectile.
 *
 * <p>The integration is copied from {@code ThrownEntity#tick}: move by the current velocity, then apply
 * drag and gravity. Doing it in exactly that order is what keeps a prediction and the server's entity at
 * the same place after the same number of ticks, so the hand-over from prediction to real projectile is
 * invisible.</p>
 */
public abstract class AbstractPredictedProjectile extends ProjectileEntity {

    /** Ticks per second the server simulates at; used to turn tick budgets into wall clock time. */
    private static final double TICKS_PER_SECOND = 20.0D;
    /** Hard cap so a projectile flying in a straight line cannot live forever. */
    private static final int MAX_AGE = 200;
    /** Fraction of the expected flight time we allow before dropping an unconfirmed prediction. */
    private static final double DESYNC_TOLERANCE = 0.35D;

    private final ProjectileKind kind;
    private final Vec3d origin;
    private final double initialSpeed;
    private final long createdMillis;
    protected int predictionAge;

    protected AbstractPredictedProjectile(ProjectileKind kind, World world, Vec3d position, Vec3d velocity) {
        // The vanilla type is deliberate: EntityRenderDispatcher picks the renderer from getType(), so
        // a prediction using its real type is drawn exactly like the projectile it stands in for.
        super(kind.type(), world);
        this.kind = kind;
        this.origin = position;
        this.initialSpeed = velocity.length();
        this.createdMillis = System.currentTimeMillis();
        this.setPosition(position.x, position.y, position.z);
        this.setVelocity(velocity);
        this.faceVelocity(velocity);
    }

    public final ProjectileKind getKind() {
        return this.kind;
    }

    public final Vec3d getOrigin() {
        return this.origin;
    }

    /**
     * The item this prediction is drawn with. Not marked {@code @Override}: {@code ProjectileEntity} does
     * not declare it, only {@code FlyingItemEntity} does, and only the item projectile implements that.
     */
    public abstract net.minecraft.item.ItemStack getStack();

    /**
     * {@code ProjectileEntity} never implements this, so every concrete projectile subclass in vanilla
     * has to. Predictions track nothing in the data tracker.
     */
    @Override
    protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder) {
    }

    /**
     * Predictions never need to round-trip through NBT.
     *
     * <p>1.21.8 replaced the {@code NbtCompound} hooks with {@code ReadView}/{@code WriteView}, which
     * is the same pair of ideas against a storage view rather than raw NBT. Both stay empty.</p>
     */
    @Override
    protected void readCustomData(net.minecraft.storage.ReadView view) {
    }

    @Override
    protected void writeCustomData(net.minecraft.storage.WriteView view) {
    }

    /**
     * Predictions are never sent to anyone, but the method is abstract on {@code Entity}, so return a
     * plain spawn packet built from this entity's own state.
     */
    @Override
    public net.minecraft.network.packet.Packet<net.minecraft.network.listener.ClientPlayPacketListener> createSpawnPacket(
            net.minecraft.server.network.EntityTrackerEntry tracker) {
        return new net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket(this, tracker);
    }

    @Override
    public void tick() {
        this.predictionAge++;
        if (this.predictionAge > MAX_AGE) {
            this.discard();
            return;
        }

        Vec3d velocity = this.getVelocity();
        double nextX = this.getX() + velocity.x;
        double nextY = this.getY() + velocity.y;
        double nextZ = this.getZ() + velocity.z;

        velocity = velocity.multiply(this.kind.drag());
        if (!this.hasNoGravity()) {
            velocity = new Vec3d(velocity.x, velocity.y - this.kind.gravity(), velocity.z);
        }
        this.setVelocity(velocity);

        if (nextY < this.getWorld().getBottomY() - 16) {
            this.discard();
            return;
        }
        this.setPosition(nextX, nextY, nextZ);
        this.faceVelocity(velocity);
    }

    /** How much wall clock time this prediction is still allowed to wait for the server. */
    public long remainingMillis() {
        double flightTicks = this.initialSpeed / Math.max(0.05D, this.kind.gravity()) * DESYNC_TOLERANCE + 20.0D;
        long elapsed = System.currentTimeMillis() - this.createdMillis;
        return Math.max(0L, (long) (flightTicks / TICKS_PER_SECOND * 1000.0D) - elapsed);
    }

    private void faceVelocity(Vec3d velocity) {
        double horizontal = velocity.horizontalLength();
        float yaw = (float) (MathHelper.atan2(velocity.x, velocity.z) * 180.0F / (float) Math.PI);
        float pitch = (float) (MathHelper.atan2(velocity.y, horizontal) * 180.0F / (float) Math.PI);
        this.setYaw(yaw);
        this.setPitch(pitch);
        this.lastYaw = yaw;
        this.lastPitch = pitch;
    }
}
