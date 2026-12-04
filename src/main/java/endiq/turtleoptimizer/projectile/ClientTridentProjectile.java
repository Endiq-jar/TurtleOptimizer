package endiq.turtleoptimizer.projectile;

import net.minecraft.entity.projectile.TridentEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A predicted thrown trident. It extends the vanilla {@code TridentEntity} so vanilla's trident model
 * renders it without any registration.
 */
public class ClientTridentProjectile extends TridentEntity {

    private final ProjectileKind kind;
    private final ItemStack stack;
    private int predictionAge;

    public ClientTridentProjectile(ProjectileKind kind, World world, Vec3d position, Vec3d velocity,
                                   ItemStack stack) {
        super(net.minecraft.entity.EntityType.TRIDENT, world);
        this.kind = kind;
        this.stack = stack == null ? ItemStack.EMPTY : stack;
        this.setPosition(position.x, position.y, position.z);
        this.setVelocity(velocity);
        this.setYaw((float) (MathHelper.atan2(velocity.x, velocity.z) * 180.0F / (float) Math.PI));
        double horizontal = velocity.horizontalLength();
        this.setPitch((float) (MathHelper.atan2(velocity.y, horizontal) * 180.0F / (float) Math.PI));
        this.prevYaw = this.getYaw();
        this.prevPitch = this.getPitch();
    }

    public ProjectileKind getKind() {
        return this.kind;
    }

    public ItemStack predictedStack() {
        return this.stack;
    }

    /** Fly without the vanilla loyalty/return logic; the server decides where the real trident goes. */
    @Override
    public void tick() {
        this.predictionAge++;
        if (this.predictionAge > 200) {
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
        this.setPosition(nextX, nextY, nextZ);
        this.updateRotation();

        if (nextY < this.world.getBottomY() - 16) {
            this.discard();
        }
    }
}
