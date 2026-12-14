import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Weapon class
 * Pure game-logic class (no AWT/Swing dependencies) that owns the player's
 * shooting behavior: it decides when a shot is allowed, keeps the live list
 * of {@link Bullet}s, advances their movement each tick, and removes the ones
 * that have flown off the top of the screen.
 *
 * The firing rate is controlled by a fixed cooldown. Holding the trigger
 * (spacebar) lets the player shoot continuously, but never faster than the
 * cooldown allows.
 *
 * Time is read through an injectable {@link Clock} rather than calling
 * {@code System.currentTimeMillis()} directly. A JUnit test can supply a fake
 * clock and advance it by exact amounts to verify the 200 ms cooldown
 * deterministically, without any real time passing.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class Weapon {

    // Minimum number of milliseconds that must elapse between two shots
    private static final long COOLDOWN_MILLIS = 200;

    // A source of the current time in milliseconds, injected for testability
    public interface Clock {
        long millis();
    }

    // The live bullets currently in flight
    private final List<Bullet> bullets;

    // Whether the trigger is currently held down
    private boolean trigger;

    // Time of the most recent shot (used to enforce the cooldown)
    private long lastShotMillis;

    // The time source
    private final Clock clock;

    /**
     * Creates a weapon driven by the real system clock.
     */
    public Weapon() {
        this(System::currentTimeMillis);
    }

    /**
     * Creates a weapon driven by the supplied clock. Used by tests to control
     * time so the cooldown can be verified without waiting in real life.
     *
     * @param clock the time source to read the current time from
     */
    public Weapon(Clock clock) {
        this.bullets = new ArrayList<>();
        this.trigger = false;
        this.clock = clock;
        // Start so far in the past that the very first pull of the trigger
        // can fire immediately.
        this.lastShotMillis = clock.millis() - COOLDOWN_MILLIS;
    }

    // --- Trigger input, called by the keyboard layer ---

    public void setTrigger(boolean active) {
        this.trigger = active;
    }

    public boolean isTrigger() {
        return trigger;
    }

    /**
     * Advances the weapon by one tick. Every bullet is moved and any that have
     * left the top of the screen are removed. If the trigger is held down and
     * the cooldown has elapsed, a new bullet is spawned at the given front
     * (muzzle) position.
     *
     * The muzzle position is passed in by the caller because it depends on
     * where the player's ship currently is.
     *
     * @param muzzleX the x position (left edge of the bolt) to spawn a new bullet at
     * @param muzzleY the y position (top edge of the bolt) to spawn a new bullet at
     */
    public void update(double muzzleX, double muzzleY) {
        // Move existing bullets and cull the off-screen ones in a single pass.
        Iterator<Bullet> it = bullets.iterator();
        while (it.hasNext()) {
            Bullet b = it.next();
            b.step();
            if (b.isOffScreen()) {
                it.remove();
            }
        }

        // Try to fire if the player is holding the trigger and the cooldown is over.
        if (trigger && canFire()) {
            bullets.add(new Bullet(muzzleX, muzzleY));
            lastShotMillis = clock.millis();
        }
    }

    /**
     * Reports whether enough time has passed since the last shot to fire again.
     *
     * @return true if the cooldown has fully elapsed
     */
    public boolean canFire() {
        return clock.millis() - lastShotMillis >= COOLDOWN_MILLIS;
    }

    // --- Accessors ---

    /**
     * Returns the bullets currently in flight. This is a live view: it should
     * be read for rendering, but only {@link #update(double, double)} should
     * change its contents.
     *
     * @return the list of active bullets
     */
    public List<Bullet> getBullets() {
        return bullets;
    }

    /**
     * @return the number of bullets currently in flight
     */
    public int bulletCount() {
        return bullets.size();
    }

    public static long getCooldownMillis() {
        return COOLDOWN_MILLIS;
    }
}
