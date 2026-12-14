import java.awt.*;

/**
 * EnemyBullet class
 * A single plasma projectile fired by an enemy. It travels straight downward,
 * the mirror image of the player's upward-travelling {@link Bullet}. The
 * vertical movement logic is kept free of any rendering so it can be
 * unit-tested with JUnit: a test can create a bullet, call {@link #step()}
 * a number of times, and assert on its position or on
 * {@link #isOffScreen(int)} without ever touching a Graphics context.
 *
 * Visually it is a round, glowing red-orange plasma orb, deliberately
 * different from the player's thin cyan laser bolt so the two are easy to
 * tell apart mid-game.
 *
 * @author Purdue CS
 * @version April 10, 2026
 */
public class EnemyBullet {

    // Size of the plasma orb's bounding box (round, unlike the player's bolt)
    private static final int WIDTH = 10;
    private static final int HEIGHT = 10;

    // Pixels the bullet travels downward each tick (slower than player bullets)
    private static final double SPEED = 4.0;

    // Position of the bullet (top-left corner of its bounding box)
    private double x;
    private double y;

    /**
     * Creates an enemy bullet whose top-left corner starts at the given
     * position.
     *
     * @param startX the initial x position (left edge of the orb)
     * @param startY the initial y position (top edge of the orb)
     */
    public EnemyBullet(double startX, double startY) {
        this.x = startX;
        this.y = startY;
    }

    // --- Pure movement logic (no rendering, fully testable) ---

    /**
     * Moves the bullet one tick straight downward. Calling this repeatedly
     * simulates the bullet falling toward the bottom of the screen.
     */
    public void step() {
        this.y += SPEED;
    }

    /**
     * Reports whether the bullet has completely left the screen through the
     * bottom edge, in which case it can be safely discarded. The bullet only
     * travels vertically, so only the bottom edge ever needs to be checked.
     *
     * @param screenHeight the height of the playable area (the screen)
     * @return true if the whole orb is below the bottom of the screen
     */
    public boolean isOffScreen(int screenHeight) {
        return y >= screenHeight;
    }

    // --- Static configuration accessors, handy for tests ---

    public static double getSpeed() {
        return SPEED;
    }

    public static int getWidth() {
        return WIDTH;
    }

    public static int getHeight() {
        return HEIGHT;
    }

    // --- Position accessors ---

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    // --- Rendering logic (kept separate from the movement logic above) ---

    /**
     * Draws this bullet as a round, glowing red-orange plasma orb using
     * Graphics2D. This method only reads state and paints; it never changes
     * the bullet's position, so the movement logic stays independently
     * testable.
     *
     * @param g the graphics context to draw on
     */
    public void draw(Graphics2D g) {
        int px = (int) x;
        int py = (int) y;

        // Smooth edges for the round orb
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        Color previous = g.getColor();

        // Outer glow: a wider, semi-transparent halo
        g.setColor(new Color(255, 80, 40, 90));
        g.fillOval(px - 2, py - 2, WIDTH + 4, HEIGHT + 4);

        // Main body: the red-orange orb
        g.setColor(new Color(255, 90, 60));
        g.fillOval(px, py, WIDTH, HEIGHT);

        // Bright warm core for the "plasma" highlight
        g.setColor(new Color(255, 210, 150));
        g.fillOval(px + WIDTH / 2 - 2, py + HEIGHT / 2 - 2, 4, 4);

        g.setColor(previous);
    }
}
