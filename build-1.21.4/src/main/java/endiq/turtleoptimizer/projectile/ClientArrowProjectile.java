package endiq.turtleoptimizer.projectile;

import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A predicted arrow. It extends the vanilla {@code ArrowEntity} on purpose: the entity renderer is
 * looked up by {@code entity.getType()}, so an arrow subclass gets vanilla's arrow model and tipped
 * texture for free without registering anything.
 */
public class ClientArrowProjectile extends ArrowEntity {

    private final ProjectileKind kind;
    private int predictionAge;

    public ClientArrowProjectile(ProjectileKind kind, World world, Vec3d position, Vec3d velocity) {
        // 1.21.1 added two ItemStack arguments to this constructor (the weapon and the ammo stack).
        // Neither affects flight, so they are the plain arrow item - the prediction is drawn, not fired.
        super(world, position.x, position.y, position.z, new ItemStack(Items.ARROW), new ItemStack(Items.ARROW));
        this.kind = kind;
        this.setVelocity(velocity);
        // Arrows are drawn along their pitch/yaw, set them the same way the server does on spawn.
        this.setYaw((float) (net.minecraft.util.math.MathHelper.atan2(velocity.x, velocity.z)
                * 180.0F / (float) Math.PI));
        double horizontal = velocity.horizontalLength();
        this.setPitch((float) (net.minecraft.util.math.MathHelper.atan2(velocity.y, horizontal)
                * 180.0F / (float) Math.PI));
        this.prevYaw = this.getYaw();
        this.prevPitch = this.getPitch();
    }

    public ProjectileKind getKind() {
        return this.kind;
    }

    public ItemStack getStack() {
        return new ItemStack(Items.ARROW);
    }

    /**
     * Fly with the same integration as the other predictions. The vanilla arrow tick would start
     * colliding and sticking client side, which the server already decides; here the prediction only
     * has to stay visually in sync until the real arrow arrives.
     */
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

        if (nextY < this.getWorld().getBottomY() - 16) {
            this.discard();
        }
    }
}
