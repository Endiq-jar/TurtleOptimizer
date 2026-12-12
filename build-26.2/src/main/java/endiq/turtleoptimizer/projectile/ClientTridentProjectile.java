package endiq.turtleoptimizer.projectile;

import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.Level;

/**
 * A predicted thrown trident. It extends the vanilla {@code ThrownTrident} so vanilla's trident model
 * renders it without any registration.
 */
public class ClientTridentProjectile extends ThrownTrident {

    private final ProjectileKind kind;
    private final ItemStack stack;
    private int predictionAge;

    @SuppressWarnings("unchecked")
    private static net.minecraft.world.entity.EntityType<? extends ThrownTrident> tridentType() {
        return (net.minecraft.world.entity.EntityType<? extends ThrownTrident>)
                net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(
                        net.minecraft.resources.Identifier.withDefaultNamespace("trident"));
    }

    public ClientTridentProjectile(ProjectileKind kind, Level world, Vec3 position, Vec3 velocity,
                                   ItemStack stack) {
        super(tridentType(), world);
        this.kind = kind;
        this.stack = stack == null ? ItemStack.EMPTY : stack;
        this.setPos(position.x, position.y, position.z);
        this.setDeltaMovement(velocity);
        this.setYRot((float) (Mth.atan2(velocity.x, velocity.z) * 180.0F / (float) Math.PI));
        double horizontal = velocity.horizontalDistance();
        this.setXRot((float) (Mth.atan2(velocity.y, horizontal) * 180.0F / (float) Math.PI));
        this.yRotO = this.getYRot();
        this.xRotO = this.getXRot();
    }

    public ProjectileKind getKind() {
        return this.kind;
    }

    public ItemStack getItem() {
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
