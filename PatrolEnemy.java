import java.awt.*;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * PatrolEnemy class
 * The first enemy type. It slides horizontally back and forth across the top
 * of the screen, reversing direction whenever it reaches a side edge, and
 * drops {@link EnemyBullet}s downward at its configured interval.
 *
 * Like the player, the enemy keeps its game logic separate from its rendering
 * so the behaviour can be unit-tested with JUnit without a Graphics context:
 * <ul>
 *   <li>{@link #stepMovement()} advances the horizontal patrol and handles the
 *       direction reversal at the boundaries.</li>
 *   <li>{@link #canFire()} and {@link #fire()} implement the timed shooting.</li>
 *   <li>{@link #advanceBullets(int)} moves the enemy's bullets and removes the
 *       ones that have left the bottom of the screen.</li>
 *   <li>{@link #update(int, int)} simply orchestrates the above once per tick.</li>
 * </ul>
 * The only rendering code lives in {@link #draw(Graphics2D, double, double,
 * int, int)} at the bottom of the file, which never changes any state.
 *
 * Firing is gated by an injectable {@link Clock} (mirroring {@link Weapon}) so
 * a test can advance time deterministically to verify the shoot interval.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class PatrolEnemy implements Sprite {

    // Size of the enemy ship's bounding box
    private static final int SHIP_WIDTH = 50;
    private static final int SHIP_HEIGHT = 40;

    // Pixels the ship slides horizontally each tick
    private static final double SPEED = 1.5;

    // Minimum milliseconds between two shots from this enemy
    private static final long SHOOT_INTERVAL_MILLIS = 1500;

    // A source of the current time in milliseconds, injected for testability
    public interface Clock {
        long millis();
    }

    // Position of the ship (top-left of its bounding box)
    private double x;
    private double y;

    // Per-instance difficulty values; defaults preserve the original behavior.
    private final double movementSpeed;
    private final long shootIntervalMillis;

    // Patrol direction: +1 moves right, -1 moves left
    private int direction;

    // Width of the playable area, used to reverse at the side edges
    private int areaWidth;

    // Whether the patrol bounds have been seeded from the frame size yet
    private boolean boundsSet = false;

    // The enemy's bullets currently in flight
    private final List<EnemyBullet> bullets;

    // The time source
    private final Clock clock;

    // Time of the most recent shot (used to enforce the interval)
    private long lastShotMillis;

    // Animation tracker for a subtle idle flicker
    private int animationStep = 0;

    /**
     * Creates a patrol enemy driven by the real system clock, starting to
     * patrol at the given position. The shot timer begins immediately.
     *
     * @param startX the initial x position (left edge of the ship)
     * @param startY the initial y position (top edge of the ship)
     */
    public PatrolEnemy(double startX, double startY) {
        this(startX, startY, 0);
    }

    /**
     * Creates a patrol enemy with a staggered shooting phase. A non-zero
     * {@code fireOffsetMillis} delays the first shot so that several enemies
     * spawned at the same time do not all fire in unison.
     *
     * @param startX           the initial x position (left edge of the ship)
     * @param startY           the initial y position (top edge of the ship)
     * @param fireOffsetMillis how far ahead of the first interval the timer
     *                         starts (0 fires as soon as the interval elapses)
     */
    public PatrolEnemy(double startX, double startY, long fireOffsetMillis) {
        this(startX, startY, fireOffsetMillis, SPEED, SHOOT_INTERVAL_MILLIS,
                System::currentTimeMillis);
    }

    /**
     * Full constructor used by tests to inject a fake clock.
     *
     * @param startX           the initial x position
     * @param startY           the initial y position
     * @param fireOffsetMillis the initial firing-phase offset
     * @param clock            the time source to read the current time from
     */
    public PatrolEnemy(double startX, double startY, long fireOffsetMillis, Clock clock) {
        this(startX, startY, fireOffsetMillis, SPEED, SHOOT_INTERVAL_MILLIS, clock);
    }

    /**
     * Creates a patrol enemy with level-specific movement and firing values.
     *
     * @param startX             the initial x position
     * @param startY             the initial y position
     * @param fireOffsetMillis   the initial firing-phase offset
     * @param movementSpeed      horizontal pixels moved per tick
     * @param shootIntervalMillis milliseconds between shots
     */
    public PatrolEnemy(double startX, double startY, long fireOffsetMillis,
            double movementSpeed, long shootIntervalMillis) {
        this(startX, startY, fireOffsetMillis, movementSpeed, shootIntervalMillis,
                System::currentTimeMillis);
    }

    /**
     * Full constructor with configurable difficulty and an injectable clock.
     */
    public PatrolEnemy(double startX, double startY, long fireOffsetMillis,
            double movementSpeed, long shootIntervalMillis, Clock clock) {
        this.x = startX;
        this.y = startY;
        this.direction = 1; // start moving right
        this.bullets = new ArrayList<>();
        this.clock = clock;
        this.movementSpeed = movementSpeed;
        this.shootIntervalMillis = shootIntervalMillis;
        // Offset the timer so staggered enemies do not shoot in sync.
        this.lastShotMillis = clock.millis() - shootIntervalMillis + fireOffsetMillis;
    }

    // --- Pure movement logic (no rendering, fully testable) ---

    /**
     * Records the width of the playable area so the patrol knows where to
     * reverse. Safe to call every tick; the value only matters for the
     * boundary check in {@link #stepMovement()}.
     *
     * @param newAreaWidth the width of the screen in pixels
     */
    public void setAreaWidth(int newAreaWidth) {
        this.areaWidth = newAreaWidth;
    }

    /**
     * Advances the horizontal patrol by one tick. When the ship's bounding
     * box would run past the left or right edge of the screen, it is snapped
     * to that edge and the direction is reversed. If the screen width is not
     * yet known, the ship simply travels in its current direction.
     */
    public void stepMovement() {
        this.x += direction * movementSpeed;

        if (areaWidth > 0) {
            double maxLeft = areaWidth - SHIP_WIDTH;
            if (x <= 0) {
                x = 0;
                direction = 1;   // bounce to the right
            } else if (x >= maxLeft) {
                x = maxLeft;
                direction = -1;  // bounce to the left
            }
        }
    }

    // --- Pure shooting logic (no rendering, fully testable) ---

    /**
     * Reports whether enough time has passed since the last shot to fire
     * again.
     *
     * @return true if the shoot interval has fully elapsed
     */
    public boolean canFire() {
        return clock.millis() - lastShotMillis >= shootIntervalMillis;
    }

    /**
     * Spawns a new bullet from the bottom-centre of the ship and resets the
     * shot timer. Callers normally check {@link #canFire()} first.
     */
    public void fire() {
        double muzzleX = x + SHIP_WIDTH / 2.0 - EnemyBullet.getWidth() / 2.0;
        double muzzleY = y + SHIP_HEIGHT;
        bullets.add(new EnemyBullet(muzzleX, muzzleY));
        lastShotMillis = clock.millis();
    }

    /**
     * Moves every bullet one tick and removes the ones that have left the
     * bottom of the screen.
     *
     * @param screenHeight the height of the playable area (the screen)
     */
    public void advanceBullets(int screenHeight) {
        Iterator<EnemyBullet> it = bullets.iterator();
        while (it.hasNext()) {
            EnemyBullet b = it.next();
            b.step();
            if (b.isOffScreen(screenHeight)) {
                it.remove();
            }
        }
    }

    /**
     * Advances the whole enemy by one tick: patrol movement, bullet motion,
     * and (when the interval has elapsed) a new shot. This is the single
     * entry point the game loop should call each frame.
     *
     * @param frameW the current width of the screen
     * @param frameH the current height of the screen
     */
    public void update(int frameW, int frameH) {
        if (!boundsSet) {
            setAreaWidth(frameW);
            boundsSet = true;
        }
        stepMovement();
        advanceBullets(frameH);
        if (canFire()) {
            fire();
        }
        animationStep++;
    }

    // --- Accessors ---

    /**
     * @return the bullets currently in flight (a live view for rendering)
     */
    public List<EnemyBullet> getBullets() {
        return bullets;
    }

    /**
     * @return the current patrol direction: +1 rightward, -1 leftward
     */
    public int getDirection() {
        return direction;
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    public static int getShipWidth() {
        return SHIP_WIDTH;
    }

    public static int getShipHeight() {
        return SHIP_HEIGHT;
    }

    public static double getSpeed() {
        return SPEED;
    }

    public double getMovementSpeed() {
        return movementSpeed;
    }

    public long getShootingIntervalMillis() {
        return shootIntervalMillis;
    }

    public static long getShootIntervalMillis() {
        return SHOOT_INTERVAL_MILLIS;
    }

    // --- Rendering logic (kept separate from the movement/shooting above) ---

    /**
     * Draws the enemy ship as a downward-pointing, red-magenta arrowhead with
     * side wings and a glowing cockpit. It uses the same flat-polygon "art
     * style" as the player's ship (body + wings + oval cockpit + glow) but is
     * mirrored vertically (it faces the player) and recoloured in hostile
     * warm tones so it reads as an enemy at a glance.
     *
     * This method only reads state and paints; it never mutates the position
     * or bullets, keeping the logic above testable in isolation.
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        int px = (int) x;
        int py = (int) y;

        // Enable smooth drawing
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Side wings (drawn first so the body overlaps them). These flare
        // outward near the top, mirroring the player's downward-flaring wings.
        g.setColor(new Color(170, 70, 90));
        Polygon leftWing = new Polygon(
                new int[] {px + 8, px, px + 18},
                new int[] {py, py - 18, py + 10},
                3);
        Polygon rightWing = new Polygon(
                new int[] {px + SHIP_WIDTH - 8, px + SHIP_WIDTH, px + SHIP_WIDTH - 18},
                new int[] {py, py - 18, py + 10},
                3);
        g.fill(leftWing);
        g.fill(rightWing);

        // Engine glow at the top (the ship faces downward, so its thrusters
        // flicker along the upper edge).
        double pulse = 0.5 + 0.5 * Math.sin(animationStep * 0.55);
        int glow = 5 + (int) (pulse * 9);
        g.setColor(new Color(255, (int) (90 + pulse * 90),
                (int) (45 + pulse * 35), (int) (170 + pulse * 85)));
        g.fillRect(px + SHIP_WIDTH / 2 - 8, py - glow, 16, glow);
        g.setColor(new Color(255, 225, 150, 220));
        g.fillRect(px + SHIP_WIDTH / 2 - 3, py - glow, 6, Math.max(2, glow / 2));

        // Main body - arrowhead pointing DOWN toward the player
        g.setColor(new Color(205, 95, 110));
        Polygon body = new Polygon(
                new int[] {px + SHIP_WIDTH / 2, px + SHIP_WIDTH - 8, px + SHIP_WIDTH - 8,
                        px + 8, px + 8},
                new int[] {py + SHIP_HEIGHT, py + 8, py,
                        py, py + 8},
                5);
        g.fill(body);
        g.setColor(new Color(120, 45, 60));
        g.draw(body);

        // Cockpit - a hostile green orb near the wide (top) end of the ship
        g.setColor(new Color(120, 255, 150));
        g.fillOval(px + SHIP_WIDTH / 2 - 6, py + 8, 12, 12);
        g.setColor(new Color(40, 130, 70));
        g.drawOval(px + SHIP_WIDTH / 2 - 6, py + 8, 12, 12);
    }
}
