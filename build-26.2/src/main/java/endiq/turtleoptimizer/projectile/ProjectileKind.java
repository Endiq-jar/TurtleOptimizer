package endiq.turtleoptimizer.projectile;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Every throwable and shootable projectile this mod predicts, with the exact physics constants vanilla
 * gives its entity. Keeping them in one enum means the prediction engine is a few lines of generic
 * integration instead of one special case per item.
 *
 * <p>Thrown item entities all inherit {@code ThrowableProjectile}, which multiplies velocity by 0.99 and
 * subtracts 0.03 gravity each tick, except the potion which overrides gravity to 0.05. Arrows and
 * tridents keep their own drag of 0.99 with 0.05 gravity and are simulated the same way here.</p>
 */
public enum ProjectileKind {

    /** Ender pearl: thrown at 1.5, no roll offset. */
    ENDER_PEARL("ender_pearl", Items.ENDER_PEARL, 1.5D, 0.0D, 0.03D, 0.99D),
    /** Snowball, thrown at 1.5. */
    SNOWBALL("snowball", Items.SNOWBALL, 1.5D, 0.0D, 0.03D, 0.99D),
    /** Egg, thrown at 1.5. */
    EGG("egg", Items.EGG, 1.5D, 0.0D, 0.03D, 0.99D),
    /** Experience bottle: 0.7 speed with a -20 degree roll so it arcs upward out of the hand. */
    EXPERIENCE_BOTTLE("experience_bottle", Items.EXPERIENCE_BOTTLE, 0.7D, -20.0D, 0.03D, 0.99D),
    /** Splash potion, 0.5 speed and a -20 degree roll. */
    SPLASH_POTION("splash_potion", Items.SPLASH_POTION, 0.5D, -20.0D, 0.05D, 0.99D),
    /** Lingering potion behaves exactly like a splash potion in flight. */
    LINGERING_POTION("splash_potion", Items.LINGERING_POTION, 0.5D, -20.0D, 0.05D, 0.99D),
    /** Bow arrow; a full draw reaches 3.0 blocks a tick, partial draws are scaled at launch. */
    ARROW("arrow", Items.ARROW, 3.0D, 0.0D, 0.05D, 0.99D),
    /** Crossbow bolt, faster than a fully drawn bow. */
    CROSSBOW_ARROW("arrow", Items.ARROW, 3.15D, 0.0D, 0.05D, 0.99D),
    /** Thrown trident. */
    TRIDENT("trident", Items.TRIDENT, 2.5D, 0.0D, 0.05D, 0.99D);

    /**
     * 26.2 removed the static {@code EntityType} constants, so each kind resolves its type from the
     * entity registry by id. The registry returns the same singleton instance the game uses, so the
     * renderer lookup and the type comparison on the spawned prediction both still match.
     *
     * <p>Potion and lingering potion both use {@code splash_potion} deliberately: that is the type
     * vanilla gives both, and it is what picks the splash-bottle renderer.</p>
     */
    /** Vanilla's fully drawn bow speed ({@code f * 3.0F} with {@code f == 1}). */
    public static final double BOW_SPEED = 3.0D;

    private final String typeId;
    private final Item item;
    private final double speed;
    private final double roll;
    private final double gravity;
    private final double drag;

    ProjectileKind(String typeId, Item item, double speed, double roll,
                   double gravity, double drag) {
        this.typeId = typeId;
        this.item = item;
        this.speed = speed;
        this.roll = roll;
        this.gravity = gravity;
        this.drag = drag;
    }

    /**
     * The vanilla entity type, used for rendering and to recognise the server's spawn packet. The bound
     * matters: {@code Projectile}'s constructor takes {@code EntityType<? extends Projectile>},
     * so a plain {@code EntityType<?>} cannot be handed to it.
     */
    @SuppressWarnings("unchecked")
    public EntityType<? extends Projectile> type() {
        // Resolved on demand: an enum constant is created during class initialisation, which happens
        // before the entity registry is necessarily populated. Reading the id later, at use time, is
        // both safe and always current.
        return (EntityType<? extends Projectile>) BuiltInRegistries.ENTITY_TYPE.getValue(
                Identifier.withDefaultNamespace(this.typeId));
    }

    /** The item the projectile is drawn with. */
    public Item item() {
        return this.item;
    }

    /** Base launch speed. */
    public double speed() {
        return this.speed;
    }

    /** Fixed roll offset added to pitch at launch (only the bottles use one). */
    public double roll() {
        return this.roll;
    }

    /** Gravity applied every tick while flying. */
    public double gravity() {
        return this.gravity;
    }

    /** Velocity multiplier applied every tick. */
    public double drag() {
        return this.drag;
    }

    /**
     * The kind thrown by a plain right click with this item, or {@code null} if it is not thrown
     * (arrows, bolts and tridents need a bow, crossbow or trident to launch).
     */
    public static ProjectileKind forThrownItem(Item item) {
        if (item == null) {
            return null;
        }
        if (item == Items.ENDER_PEARL) {
            return ENDER_PEARL;
        }
        if (item == Items.SNOWBALL) {
            return SNOWBALL;
        }
        if (item == Items.EGG) {
            return EGG;
        }
        if (item == Items.EXPERIENCE_BOTTLE) {
            return EXPERIENCE_BOTTLE;
        }
        if (item == Items.SPLASH_POTION) {
            return SPLASH_POTION;
        }
        if (item == Items.LINGERING_POTION) {
            return LINGERING_POTION;
        }
        return null;
    }
}
