import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * PickupSpawner class
 * Pure game-logic helper (no AWT/Swing rendering) that decides WHEN and WHERE
 * collectible {@link Pickup}s appear. It is the single place the spawn rules
 * live so they can be unit-tested with JUnit without any Graphics context or a
 * running game loop.
 *
 * The rules implemented here are:
 * <ul>
 *   <li>Every {@link #SPAWN_INTERVAL_TICKS} animation ticks the spawner tries
 *       to place one new item.</li>
 *   <li>The item's type (health or crystal) is chosen at random.</li>
 *   <li>At most {@link #MAX_PER_TYPE} items of each kind may be on screen at
 *       once; a spawn of a full type is simply skipped that tick.</li>
 *   <li>A candidate position must lie fully inside the play area and must not
 *       overlap any {@link Asteroid} or the player's bounding box. If a few
 *       random attempts all fail, nothing spawns that tick.</li>
 * </ul>
 *
 * The randomness is driven by an injectable {@link Random} (seeded for tests)
 * so a JUnit test can call {@link #step} with fixed arguments and assert on the
 * exact positions/type returned. The spawner never draws anything: rendering is
 * entirely the job of {@link Pickup}.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public final class PickupSpawner {

    /** Maximum number of health items (or crystals) allowed on screen at once. */
    public static final int MAX_PER_TYPE = 2;

    /** Number of animation ticks (~seconds at 64ms) between spawn attempts. */
    public static final int SPAWN_INTERVAL_TICKS = 47;

    /** How many random candidate positions to try before giving up for a tick. */
    private static final int MAX_SPAWN_ATTEMPTS = 12;

    // Margin (pixels) kept between a spawn and the edge of the play area.
    private static final int EDGE_MARGIN = 12;

    // Source of randomness, injected so tests are deterministic.
    private final Random rand;

    // Ticks remaining until the next spawn attempt.
    private int countdown;

    /**
     * Creates a spawner seeded for reproducible behaviour, with the first spawn
     * one interval away.
     */
    public PickupSpawner() {
        this(new Random(1234L));
    }

    /**
     * Creates a spawner driven by the supplied random source.
     *
     * @param rand the randomness source used to choose types and positions
     */
    public PickupSpawner(Random rand) {
        this.rand = rand;
        this.countdown = SPAWN_INTERVAL_TICKS;
    }

    /**
     * Advances the spawn timer by one tick and, when an interval has elapsed,
     * tries to place a new item.
     *
     * @param areaWidth  the width of the play area
     * @param areaHeight the height of the play area
     * @param asteroids  the current asteroids, which the item must avoid
     * @param playerX    the player's current left edge
     * @param playerY    the player's current top edge
     * @param playerW    the player's bounding-box width
     * @param playerH    the player's bounding-box height
     * @param existing   the pickups currently on screen (used for the per-type
     *                   cap); this list is NOT modified by this method
     * @return the (possibly empty) list of newly spawned pickups to add to the
     *         game
     */
    public List<Pickup> step(int areaWidth, int areaHeight,
            List<Asteroid> asteroids,
            double playerX, double playerY, double playerW, double playerH,
            List<Pickup> existing) {
        List<Pickup> spawned = new ArrayList<>();
        countdown--;
        if (countdown > 0) {
            return spawned;
        }
        // Reset the timer for the next interval whether or not we manage to
        // place an item this tick, so intervals stay regular.
        countdown = SPAWN_INTERVAL_TICKS;

        Pickup p = trySpawn(areaWidth, areaHeight, asteroids,
                playerX, playerY, playerW, playerH, existing);
        if (p != null) {
            spawned.add(p);
        }
        return spawned;
    }

    /**
     * Chooses a random type that is still under the on-screen cap and finds a
     * safe position for it. Package-visible so tests can call it directly.
     *
     * @return a new pickup, or null if no type is available or no safe spot
     *         could be found within {@link #MAX_SPAWN_ATTEMPTS} tries
     */
    public Pickup trySpawn(int areaWidth, int areaHeight,
            List<Asteroid> asteroids,
            double playerX, double playerY, double playerW, double playerH,
            List<Pickup> existing) {
        if (areaWidth <= 0 || areaHeight <= 0) {
            return null;
        }
        // Pick which type to attempt. Try the first random choice, and fall
        // back to the other type only if the first is already at its cap, so a
        // full type never blocks the other from spawning.
        Pickup.Type first = (rand.nextBoolean())
                ? Pickup.Type.HEALTH : Pickup.Type.CRYSTAL;
        Pickup.Type second = (first == Pickup.Type.HEALTH)
                ? Pickup.Type.CRYSTAL : Pickup.Type.HEALTH;

        if (countType(existing, first) < MAX_PER_TYPE) {
            return place(first, areaWidth, areaHeight, asteroids,
                    playerX, playerY, playerW, playerH);
        }
        if (countType(existing, second) < MAX_PER_TYPE) {
            return place(second, areaWidth, areaHeight, asteroids,
                    playerX, playerY, playerW, playerH);
        }
        return null;
    }

    // Finds a non-overlapping position for a pickup of the given type, or null.
    private Pickup place(Pickup.Type type, int areaWidth, int areaHeight,
            List<Asteroid> asteroids,
            double playerX, double playerY, double playerW, double playerH) {
        int size = Pickup.getSize();
        for (int attempt = 0; attempt < MAX_SPAWN_ATTEMPTS; attempt++) {
            double sx = EDGE_MARGIN + rand.nextDouble()
                    * Math.max(0.0, areaWidth - size - 2 * EDGE_MARGIN);
            double sy = EDGE_MARGIN + rand.nextDouble()
                    * Math.max(0.0, areaHeight - size - 2 * EDGE_MARGIN);
            if (isSafe(sx, sy, size, asteroids, playerX, playerY, playerW, playerH)) {
                return new Pickup(sx, sy, type);
            }
        }
        return null;
    }

    // A candidate box is safe when it sits inside the area and overlaps neither
    // an asteroid nor the player.
    private static boolean isSafe(double sx, double sy, int size,
            List<Asteroid> asteroids,
            double playerX, double playerY, double playerW, double playerH) {
        for (Asteroid a : asteroids) {
            if (Collision.overlaps(sx, sy, size, size,
                    a.getX(), a.getY(), a.getWidth(), a.getHeight())) {
                return false;
            }
        }
        if (Collision.overlaps(sx, sy, size, size,
                playerX, playerY, (int) playerW, (int) playerH)) {
            return false;
        }
        return true;
    }

    /**
     * Counts how many pickups of the given type are present in the list.
     *
     * @param pickups the pickups to scan
     * @param type    the type to count
     * @return the number of pickups whose type matches
     */
    public static int countType(List<Pickup> pickups, Pickup.Type type) {
        int n = 0;
        for (Pickup p : pickups) {
            if (p.getType() == type) {
                n++;
            }
        }
        return n;
    }

    /**
     * @return the ticks remaining before the next spawn attempt (for tests)
     */
    public int getCountdown() {
        return countdown;
    }
}
