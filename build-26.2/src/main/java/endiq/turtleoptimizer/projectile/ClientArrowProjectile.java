package endiq.turtleoptimizer.projectile;

import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

/**
 * A predicted arrow. It extends the vanilla {@code Arrow} on purpose: the entity renderer is
 * looked up by {@code entity.getType()}, so an arrow subclass gets vanilla's arrow model and tipped
 * texture for free without registering anything.
 */
public class ClientArrowProjectile extends Arrow {

    private final ProjectileKind kind;
    private int predictionAge;

    public ClientArrowProjectile(ProjectileKind kind, Level world, Vec3 position, Vec3 velocity) {
        // 1.21.1 added two ItemStack arguments to this constructor (the weapon and the ammo stack).
        // Neither affects flight, so they are the plain arrow item - the prediction is drawn, not fired.
        super(world, position.x, position.y, position.z, new ItemStack(Items.ARROW), new ItemStack(Items.ARROW));
        this.kind = kind;
        this.setDeltaMovement(velocity);
        // Arrows are drawn along their pitch/yaw, set them the same way the server does on spawn.
        this.setYRot((float) (Mth.atan2(velocity.x, velocity.z)
                * 180.0F / (float) Math.PI));
        double horizontal = velocity.horizontalDistance();
        this.setXRot((float) (Mth.atan2(velocity.y, horizontal)
                * 180.0F / (float) Math.PI));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    public ProjectileKind getKind() {
        return this.kind;
    }

    public ItemStack getItem() {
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
        Vec3 velocity = this.getDeltaMovement();
        double nextX = this.getX() + velocity.x;
        double nextY = this.getY() + velocity.y;
        double nextZ = this.getZ() + velocity.z;

        velocity = velocity.multiply(this.kind.drag(), this.kind.drag(), this.kind.drag());
        if (!this.isNoGravity()) {
            velocity = new Vec3(velocity.x, velocity.y - this.kind.gravity(), velocity.z);
        }
        this.setDeltaMovement(velocity);
        this.setPos(nextX, nextY, nextZ);
        this.updateRotation();

        if (nextY < this.level().getMinY() - 16) {
            this.discard();
        }
    }
}
