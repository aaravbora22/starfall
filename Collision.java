import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Collision class
 * A pure game-logic helper (no AWT/Swing imports, no rendering) that decides
 * when two axis-aligned bounding boxes overlap and resolves the specific
 * collisions for this game:
 * <ul>
 *   <li>player {@link Bullet}s against {@link PatrolEnemy} ships,</li>
 *   <li>player {@link Bullet}s against the {@link Boss},</li>
 *   <li>enemy {@link EnemyBullet}s against the {@link Player},</li>
 *   <li>enemy ships directly against the {@link Player}.</li>
 * </ul>
 *
 * The detection rules deliberately exclude friendly fire: player bullets are
 * only ever tested against enemies (never the player), and enemy bullets are
 * only tested against the player (never other enemies). This class is the
 * single place the geometry lives so it can be unit-tested with JUnit without
 * a Graphics context — a test builds real {@link Weapon}, {@link PatrolEnemy}
 * and {@link Player} objects, calls one of the {@code resolve*} methods, and
 * asserts on the returned flags and on the resulting bullet/enemy lists.
 *
 * The collision resolvers consume projectiles that hit and never touch a
 * Graphics object. Boss hits also delegate health changes to {@link Boss}.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public final class Collision {

    // Utility class: not meant to be instantiated.
    private Collision() {
    }

    /**
     * Axis-aligned bounding-box overlap test. Two rectangles overlap if and
     * only if each one is to the left of, right of, above, and below the other
     * in an overlapping way. Touching exactly at an edge (a shared boundary
     * with no interior overlap) is NOT considered a collision.
     *
     * @param x1 top-left x of the first box
     * @param y1 top-left y of the first box
     * @param w1 width of the first box
     * @param h1 height of the first box
     * @param x2 top-left x of the second box
     * @param y2 top-left y of the second box
     * @param w2 width of the second box
     * @param h2 height of the second box
     * @return true if the two bounding boxes overlap
     */
    public static boolean overlaps(double x1, double y1, int w1, int h1,
            double x2, double y2, int w2, int h2) {
        return x1 < x2 + w2 && x1 + w1 > x2
                && y1 < y2 + h2 && y1 + h1 > y2;
    }

    /**
     * Tests every live player bullet against every enemy ship. When a bullet
     * hits a ship both are consumed: the bullet is removed from the weapon
     * immediately, and the enemy is added to the returned "destroyed" list so
     * the caller can drop it from its own collections. An enemy can be hit at
     * most once per call (subsequent bullets in the same frame skip already
     * destroyed enemies), and a bullet that hits one enemy is not checked
     * against any others.
     *
     * Player bullets are never compared against the player, satisfying the
     * no-friendly-fire rule.
     *
     * @param weapon  the player's weapon whose bullets are tested and culled
     * @param enemies the current (alive) enemies to test bullets against
     * @return the list of enemies that were destroyed this call (in hit order)
     */
    public static List<PatrolEnemy> resolvePlayerBulletsVsEnemies(
            Weapon weapon, List<PatrolEnemy> enemies) {
        List<PatrolEnemy> destroyed = new ArrayList<>();
        List<Bullet> bullets = weapon.getBullets();

        // Iterate with an explicit iterator so hit bullets can be removed
        // safely mid-loop without a ConcurrentModificationException.
        Iterator<Bullet> bit = bullets.iterator();
        while (bit.hasNext()) {
            Bullet b = bit.next();
            for (PatrolEnemy e : enemies) {
                // Skip enemies already destroyed by an earlier bullet this
                // frame so they are not reported twice.
                if (destroyed.contains(e)) {
                    continue;
                }
                if (overlaps(b.getX(), b.getY(), Bullet.getWidth(), Bullet.getHeight(),
                        e.getX(), e.getY(), PatrolEnemy.getShipWidth(),
                        PatrolEnemy.getShipHeight())) {
                    bit.remove();      // consume the bullet
                    destroyed.add(e);  // queue the enemy for removal
                    break;             // one bullet cannot pierce multiple ships
                }
            }
        }
        return destroyed;
    }

    /**
     * Tests every enemy bullet against the player. A bullet that hits the
     * player is removed from its owner's list, and the method reports whether
     * the player was hit at least once this call.
     *
     * Enemy bullets are never compared against enemies, satisfying the
     * no-friendly-fire rule.
     *
     * @param enemies the current (alive) enemies whose bullets are tested
     * @param player  the player to test the bullets against
     * @return true if at least one enemy bullet hit the player
     */
    public static boolean resolveEnemyBulletsVsPlayer(
            List<PatrolEnemy> enemies, Player player) {
        boolean hit = false;
        double px = player.getX();
        double py = player.getY();
        int pw = Player.getShipWidth();
        int ph = Player.getShipHeight();

        for (PatrolEnemy e : enemies) {
            // Use an iterator so hitting bullets are removed safely.
            Iterator<EnemyBullet> it = e.getBullets().iterator();
            while (it.hasNext()) {
                EnemyBullet b = it.next();
                if (overlaps(b.getX(), b.getY(), EnemyBullet.getWidth(),
                        EnemyBullet.getHeight(), px, py, pw, ph)) {
                    it.remove();
                    hit = true;
                }
            }
        }
        return hit;
    }

    /**
     * Tests every enemy ship's bounding box against the player's ship. Used to
     * detect a direct body-to-body collision (ramming). It does not remove
     * anything; it only reports whether the player and any enemy overlap.
     *
     * @param enemies the current (alive) enemies
     * @param player  the player
     * @return true if any enemy ship overlaps the player's ship
     */
    public static boolean resolveEnemyShipsVsPlayer(
            List<PatrolEnemy> enemies, Player player) {
        double px = player.getX();
        double py = player.getY();
        int pw = Player.getShipWidth();
        int ph = Player.getShipHeight();

        for (PatrolEnemy e : enemies) {
            if (overlaps(e.getX(), e.getY(), PatrolEnemy.getShipWidth(),
                    PatrolEnemy.getShipHeight(), px, py, pw, ph)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Same geometry as {@link #resolveEnemyBulletsVsPlayer(List, Player)} but
     * returns how many individual bullets struck the player instead of a simple
     * yes/no. Every bullet that hits is still removed from its owner's list.
     *
     * The health rule ("reduce health by 10 for every bullet that hits") needs a
     * per-hit count, so this variant exists alongside the boolean one to keep
     * the existing detection API intact. Like the others it touches only the
     * bullet lists, never a Graphics object, so it is fully unit-testable.
     *
     * @param enemies the current (alive) enemies whose bullets are tested
     * @param player  the player to test the bullets against
     * @return the number of enemy bullets that hit the player this call
     */
    public static int countEnemyBulletsVsPlayer(
            List<PatrolEnemy> enemies, Player player) {
        int hits = 0;
        for (PatrolEnemy e : enemies) {
            hits += countBulletsVsPlayer(e.getBullets(), player);
        }
        return hits;
    }

    /**
     * Counts hits from a separate projectile list, such as boss bullets.
     * Every bullet that hits is removed and each hit counts as one player hit.
     */
    public static int countBulletsVsPlayer(List<EnemyBullet> bullets, Player player) {
        int hits = 0;
        double px = player.getX();
        double py = player.getY();
        int pw = Player.getShipWidth();
        int ph = Player.getShipHeight();

        Iterator<EnemyBullet> it = bullets.iterator();
        while (it.hasNext()) {
            EnemyBullet b = it.next();
            if (overlaps(b.getX(), b.getY(), EnemyBullet.getWidth(),
                    EnemyBullet.getHeight(), px, py, pw, ph)) {
                it.remove();
                hits++;
            }
        }
        return hits;
    }

    /**
     * Same test as {@link #resolveEnemyShipsVsPlayer(List, Player)} but returns
     * the actual set of enemy ships overlapping the player instead of a yes/no
     * flag. The ramming rule ("reduce health by 20 and remove the enemy") needs
     * to know which enemies to drop, so this variant returns them in the order
     * encountered, each at most once.
     *
     * This method removes nothing and mutates nothing; it only reports the
     * overlapping enemies so the caller can update its own collections. That
     * keeps the detection pure and testable.
     *
     * @param enemies the current (alive) enemies
     * @param player  the player
     * @return the enemies whose ship bounding box overlaps the player's ship
     */
    public static List<PatrolEnemy> findEnemyShipsCollidingWithPlayer(
            List<PatrolEnemy> enemies, Player player) {
        List<PatrolEnemy> rammed = new ArrayList<>();
        double px = player.getX();
        double py = player.getY();
        int pw = Player.getShipWidth();
        int ph = Player.getShipHeight();

        for (PatrolEnemy e : enemies) {
            if (overlaps(e.getX(), e.getY(), PatrolEnemy.getShipWidth(),
                    PatrolEnemy.getShipHeight(), px, py, pw, ph)) {
                rammed.add(e);
            }
        }
        return rammed;
    }

    /**
     * Tests every live player bullet against every chase enemy ship. When a
     * bullet hits a ship both are consumed: the bullet is removed from the
     * weapon immediately, and the enemy is added to the returned "destroyed"
     * list so the caller can drop it from its own collections. An enemy can be
     * hit at most once per call (subsequent bullets in the same frame skip
     * already destroyed enemies), and a bullet that hits one enemy is not
     * checked against any others.
     *
     * @param weapon the player's weapon whose bullets are tested and culled
     * @param enemies the current (alive) chase enemies to test bullets against
     * @return the list of chase enemies that were destroyed this call
     */
    public static List<ChaseEnemy> resolvePlayerBulletsVsChaseEnemies(
            Weapon weapon, List<ChaseEnemy> enemies) {
        List<ChaseEnemy> destroyed = new ArrayList<>();
        List<Bullet> bullets = weapon.getBullets();

        Iterator<Bullet> bit = bullets.iterator();
        while (bit.hasNext()) {
            Bullet b = bit.next();
            for (ChaseEnemy e : enemies) {
                if (destroyed.contains(e)) {
                    continue;
                }
                if (overlaps(b.getX(), b.getY(), Bullet.getWidth(), Bullet.getHeight(),
                        e.getX(), e.getY(), ChaseEnemy.getShipWidth(),
                        ChaseEnemy.getShipHeight())) {
                    bit.remove();
                    destroyed.add(e);
                    break;
                }
            }
        }
        return destroyed;
    }

    /**
     * Tests player bullets against the boss. Every overlapping bullet is
     * consumed and applies one boss hit.
     *
     * @param weapon the player's weapon whose bullets are tested and culled
     * @param boss the boss to test against
     * @return true only if this call defeated the boss
     */
    public static boolean resolvePlayerBulletsVsBoss(Weapon weapon, Boss boss) {
        boolean defeated = false;
        List<Bullet> bullets = weapon.getBullets();
        Iterator<Bullet> bit = bullets.iterator();
        while (bit.hasNext()) {
            Bullet bullet = bit.next();
            if (overlaps(bullet.getX(), bullet.getY(),
                    Bullet.getWidth(), Bullet.getHeight(),
                    boss.getX(), boss.getY(),
                    Boss.getBossWidth(), Boss.getBossHeight())) {
                bit.remove();
                if (boss.takeBulletHit()) {
                    defeated = true;
                }
            }
        }
        return defeated;
    }

    /**
     * Tests every chase enemy ship's bounding box against the player's ship
     * and returns the set of colliding enemies. The caller can then remove
     * them and apply the appropriate damage.
     *
     * @param enemies the current (alive) chase enemies
     * @param player  the player
     * @return the chase enemies whose ship bounding box overlaps the player's
     */
    public static List<ChaseEnemy> findChaseShipsCollidingWithPlayer(
            List<ChaseEnemy> enemies, Player player) {
        List<ChaseEnemy> rammed = new ArrayList<>();
        double px = player.getX();
        double py = player.getY();
        int pw = Player.getShipWidth();
        int ph = Player.getShipHeight();

        for (ChaseEnemy e : enemies) {
            if (overlaps(e.getX(), e.getY(), ChaseEnemy.getShipWidth(),
                    ChaseEnemy.getShipHeight(), px, py, pw, ph)) {
                rammed.add(e);
            }
        }
        return rammed;
    }

    /**
     * Tests every live player bullet against every asteroid. A bullet that hits
     * an asteroid is removed from the weapon (the rock absorbs it); the asteroid
     * itself is never destroyed. A bullet that hits one asteroid is not checked
     * against any others.
     *
     * This method mutates only the bullet list, never a Graphics object, so it
     * is fully unit-testable.
     *
     * @param weapon    the player's weapon whose bullets are tested and culled
     * @param asteroids the current asteroids to test bullets against
     */
    public static void resolvePlayerBulletsVsAsteroids(
            Weapon weapon, List<Asteroid> asteroids) {
        List<Bullet> bullets = weapon.getBullets();
        Iterator<Bullet> bit = bullets.iterator();
        while (bit.hasNext()) {
            Bullet b = bit.next();
            for (Asteroid a : asteroids) {
                if (overlaps(b.getX(), b.getY(), Bullet.getWidth(), Bullet.getHeight(),
                        a.getX(), a.getY(), a.getWidth(), a.getHeight())) {
                    bit.remove(); // the rock absorbs the bullet
                    break;        // one bullet cannot pierce multiple rocks
                }
            }
        }
    }

    /**
     * Tests every enemy bullet (from both patrol enemies and chase enemies)
     * against every asteroid. A bullet that hits an asteroid is removed from its
     * owner's list; the asteroid is never destroyed.
     *
     * Like the other resolvers this mutates only bullet lists, not a Graphics
     * object, so the detection stays pure and testable.
     *
     * @param patrolEnemies the patrol enemies whose bullets are tested
     * @param asteroids     the current asteroids to test bullets against
     */
    public static void resolveEnemyBulletsVsAsteroids(
            List<PatrolEnemy> patrolEnemies, List<Asteroid> asteroids) {
        for (PatrolEnemy e : patrolEnemies) {
            resolveBulletsVsAsteroids(e.getBullets(), asteroids);
        }
    }

    public static void resolveBulletsVsAsteroids(
            List<EnemyBullet> bullets, List<Asteroid> asteroids) {
        Iterator<EnemyBullet> it = bullets.iterator();
        while (it.hasNext()) {
            EnemyBullet b = it.next();
            for (Asteroid a : asteroids) {
                if (overlaps(b.getX(), b.getY(), EnemyBullet.getWidth(),
                        EnemyBullet.getHeight(), a.getX(), a.getY(),
                        a.getWidth(), a.getHeight())) {
                    it.remove();
                    break;
                }
            }
        }
    }

    /**
     * Tests every pickup's bounding box against the player's ship and returns
     * the set of items the player is currently overlapping. The caller then
     * applies each item's effect (see {@link GameState}) and removes it.
     *
     * This method mutates nothing — it only reports the overlapping pickups so
     * the detection stays pure and unit-testable without a Graphics context.
     *
     * @param pickups the current pickups on screen
     * @param player  the player
     * @return the pickups whose bounding box overlaps the player's ship
     */
    public static List<Pickup> findPickupsCollidingWithPlayer(
            List<Pickup> pickups, Player player) {
        List<Pickup> collected = new ArrayList<>();
        double px = player.getX();
        double py = player.getY();
        int pw = Player.getShipWidth();
        int ph = Player.getShipHeight();

        for (Pickup p : pickups) {
            if (overlaps(p.getX(), p.getY(), Pickup.getSize(), Pickup.getSize(),
                    px, py, pw, ph)) {
                collected.add(p);
            }
        }
        return collected;
    }
}
