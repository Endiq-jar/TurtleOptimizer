package endiq.turtleoptimizer.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * The attack strength ticker is a {@code protected} field on {@link LivingEntity}, not a field on
 * {@code Minecraft}. A mixin on the client cannot touch it, so it is reached through an accessor.
 *
 * <p>Yarn's 1.19.2/1.21.1 names put a {@code attackCooldown} on the client class, which is what the
 * original code shadowed. That field does not exist in Mojang names at all - the ticker has always been
 * on the entity - so the shadow could never have loaded.</p>
 */
@Mixin(LivingEntity.class)
public interface LivingEntityAccessor {

    @Accessor("attackStrengthTicker")
    int turtle$getAttackStrengthTicker();

    @Accessor("attackStrengthTicker")
    void turtle$setAttackStrengthTicker(int ticks);
}
