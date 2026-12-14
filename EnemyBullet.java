import java.awt.*;

/**
 * EnemyBullet class
 * A single plasma projectile fired by an enemy. Patrol bullets travel straight
 * downward; boss bullets can travel in a normalized aimed direction. The
 * movement logic is kept free of any rendering so it can be
 * unit-tested with JUnit: a test can create a bullet, call {@link #step()}
 * a number of times, and assert on its position or on
 * {@link #isOffScreen(int)} without ever touching a Graphics context.
 *
 * Visually it is a round, glowing red-orange plasma orb, deliberately
 * different from the player's thin cyan laser bolt so the two are easy to
 * tell apart mid-game.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class EnemyBullet {

    // Size of the plasma orb's bounding box (round, unlike the player's bolt)
    private static final int WIDTH = 10;
    private static final int HEIGHT = 10;

    // Pixels the bullet travels each tick (slower than player bullets)
    private static final double SPEED = 4.0;

    // Position of the bullet (top-left corner of its bounding box)
    private double x;
    private double y;
    private final double velocityX;
    private final double velocityY;

    /**
     * Creates an enemy bullet whose top-left corner starts at the given
     * position.
     *
     * @param startX the initial x position (left edge of the orb)
     * @param startY the initial y position (top edge of the orb)
     */
    public EnemyBullet(double startX, double startY) {
        this(startX, startY, 0, SPEED);
    }

    /**
     * Creates a bullet moving in the supplied direction at the standard speed.
     * Direction values are normalized so diagonal bullets do not travel faster.
     *
     * @param startX initial left edge
     * @param startY initial top edge
     * @param directionX horizontal direction component
     * @param directionY vertical direction component
     */
    public EnemyBullet(double startX, double startY,
            double directionX, double directionY) {
        this.x = startX;
        this.y = startY;
        double magnitude = Math.hypot(directionX, directionY);
        if (magnitude == 0) {
            this.velocityX = 0;
            this.velocityY = SPEED;
        } else {
            this.velocityX = directionX / magnitude * SPEED;
            this.velocityY = directionY / magnitude * SPEED;
        }
    }

    // --- Pure movement logic (no rendering, fully testable) ---

    /**
     * Moves the bullet one tick along its configured direction.
     */
    public void step() {
        this.x += velocityX;
        this.y += velocityY;
    }

    /**
     * Reports whether this default downward-moving bullet has left the screen
     * through the bottom edge.
     *
     * @param screenHeight the height of the playable area (the screen)
     * @return true if the whole orb is below the bottom of the screen
     */
    public boolean isOffScreen(int screenHeight) {
        return y >= screenHeight;
    }

    /**
     * Checks all four edges for bullets that can travel in any direction.
     */
    public boolean isOffScreen(int screenWidth, int screenHeight) {
        return x + WIDTH < 0 || x >= screenWidth
                || y + HEIGHT < 0 || y >= screenHeight;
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
