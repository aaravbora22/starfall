/**
 * GameState class
 *
 * A pure game-logic helper (no AWT/Swing imports, no rendering) that owns the
 * player's health and score and the resulting game-over condition. It is the
 * single place the health/scoring rules live so they can be unit-tested with
 * JUnit without a Graphics context or a running game loop.
 *
 * The rules implemented here are:
 * <ul>
 *   <li>The player starts at {@link #MAX_HEALTH} and a score of 0.</li>
 *   <li>A single enemy bullet hit costs {@link #BULLET_DAMAGE} health.</li>
 *   <li>A direct enemy-ship collision (ramming) costs {@link #SHIP_DAMAGE}
 *       health and does NOT award any points.</li>
 *   <li>Destroying an enemy with a player bullet awards {@link #ENEMY_POINTS}
 *       to the score.</li>
 *   <li>Health is always clamped to the range {@code [0, MAX_HEALTH]}, and the
 *       score never decreases.</li>
 *   <li>Once health reaches 0 the game is over ({@link #isGameOver()} returns
 *       {@code true}); damage and score changes are then ignored so the state
 *       freezes.</li>
 * </ul>
 *
 * This class deliberately knows nothing about enemies, bullets, or rendering:
 * callers report events (a bullet hit happened, an enemy was destroyed, etc.)
 * and read back the new health/score. Deciding *whether* an event happened is
 * the job of the {@link Collision} helpers; drawing the values is the job of
 * {@link GamePanel}. Keeping these concerns apart lets each be tested in
 * isolation.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public final class GameState {

    /** The maximum (and starting) health the player can have. */
    public static final int MAX_HEALTH = 100;

    /** Health lost each time a single enemy bullet hits the player. */
    public static final int BULLET_DAMAGE = 10;

    /** Health lost each time an enemy ship rams the player. */
    public static final int SHIP_DAMAGE = 20;

    /** Score awarded each time the player destroys an enemy. */
    public static final int ENEMY_POINTS = 100;

    /** Score awarded each time the player destroys a chase enemy. */
    public static final int CHASE_ENEMY_POINTS = 150;

    /** Health restored when the player collects a health pickup. */
    public static final int HEALTH_PICKUP_AMOUNT = 20;

    /** Score awarded when the player collects an energy crystal. */
    public static final int CRYSTAL_POINTS = 50;

    /** Score awarded for defeating the final-level boss. */
    public static final int BOSS_POINTS = 1000;

    // Current hit points, always kept within [0, MAX_HEALTH].
    private int health;

    // Accumulated score, never negative and never decreases.
    private int score;

    /**
     * Creates a fresh state with full health and a score of 0.
     */
    public GameState() {
        this.health = MAX_HEALTH;
        this.score = 0;
    }

    /**
     * Restores the initial health and score for a new game.
     */
    public void reset() {
        this.health = MAX_HEALTH;
        this.score = 0;
    }

    // --- Mutations: report a game event, let the state apply the rules ---

    /**
     * Applies the damage from a single enemy bullet hitting the player. If the
     * game is already over, this does nothing.
     */
    public void applyBulletHit() {
        if (isGameOver()) {
            return;
        }
        health = clampHealth(health - BULLET_DAMAGE);
    }

    /**
     * Applies the damage from an enemy ship ramming the player. This costs more
     * health than a bullet and awards no points. If the game is already over,
     * this does nothing.
     */
    public void applyShipCollision() {
        if (isGameOver()) {
            return;
        }
        health = clampHealth(health - SHIP_DAMAGE);
    }

    /**
     * Awards the points for destroying an enemy with a player bullet. If the
     * game is already over, this does nothing (no further scoring).
     */
    public void addEnemyKill() {
        if (isGameOver()) {
            return;
        }
        score += ENEMY_POINTS;
    }

    /**
     * Awards the points for destroying a chase enemy with a player bullet. If
     * the game is already over, this does nothing (no further scoring).
     */
    public void addChaseEnemyKill() {
        if (isGameOver()) {
            return;
        }
        score += CHASE_ENEMY_POINTS;
    }

    /**
     * Applies the effect of collecting a health pickup: it restores
     * {@link #HEALTH_PICKUP_AMOUNT} health, clamped so the total never exceeds
     * {@link #MAX_HEALTH}. Once the game is over this does nothing.
     */
    public void applyHealthPickup() {
        if (isGameOver()) {
            return;
        }
        health = clampHealth(health + HEALTH_PICKUP_AMOUNT);
    }

    /**
     * Applies the effect of collecting an energy crystal: it adds
     * {@link #CRYSTAL_POINTS} to the score. Once the game is over this does
     * nothing (no further scoring).
     */
    public void addCrystalPoints() {
        if (isGameOver()) {
            return;
        }
        score += CRYSTAL_POINTS;
    }

    /**
     * Awards points for defeating the boss. If the game is already over, this
     * does nothing.
     */
    public void addBossKill() {
        if (isGameOver()) {
            return;
        }
        score += BOSS_POINTS;
    }

    /**
     * Clamps a health value into the legal {@code [0, MAX_HEALTH]} range.
     *
     * @param value the candidate health
     * @return {@code value} bounded between 0 and {@link #MAX_HEALTH}
     */
    private static int clampHealth(int value) {
        if (value < 0) {
            return 0;
        }
        if (value > MAX_HEALTH) {
            return MAX_HEALTH;
        }
        return value;
    }

    // --- Queries used by the renderer and the game loop ---

    /**
     * @return the current health, always within {@code [0, MAX_HEALTH]}
     */
    public int getHealth() {
        return health;
    }

    /**
     * @return the current score, always {@code >= 0}
     */
    public int getScore() {
        return score;
    }

    /**
     * @return true once the player's health has reached 0
     */
    public boolean isGameOver() {
        return health <= 0;
    }
}
