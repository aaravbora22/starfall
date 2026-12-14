import java.awt.*;

/**
 * Bullet class
 * A single laser projectile fired by the player. The vertical movement logic
 * is kept intentionally free of any rendering so it can be unit-tested with
 * JUnit: a test can create a bullet, call {@link #step()} a number of times,
 * and assert on its position or on {@link #isOffScreen(int)} without ever
 * touching a Graphics context.
 *
 * The only AWT dependency is the {@link #draw(Graphics2D)} method at the very
 * bottom of the file, which renders the bullet as a small glowing laser bolt.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class Bullet {

    // Size of the laser bolt's bounding box
    private static final int WIDTH = 4;
    private static final int HEIGHT = 14;

    // Pixels the bullet travels upward each tick
    private static final double SPEED = 8.0;

    // Position of the bullet (top-left corner of its bounding box)
    private double x;
    private double y;

    /**
     * Creates a bullet whose top-left corner starts at the given position.
     *
     * @param startX the initial x position (left edge of the bolt)
     * @param startY the initial y position (top edge of the bolt)
     */
    public Bullet(double startX, double startY) {
        this.x = startX;
        this.y = startY;
    }

    // --- Pure movement logic (no rendering, fully testable) ---

    /**
     * Moves the bullet one tick straight upward. Calling this repeatedly
     * simulates the bullet travelling toward the top of the screen.
     */
    public void step() {
        this.y -= SPEED;
    }

    /**
     * Reports whether the bullet has completely left the screen through the
     * top edge, in which case it can be safely discarded. The bullet only
     * travels vertically, so only the top edge ever needs to be checked.
     *
     * @return true if the whole bolt is above the top of the screen
     */
    public boolean isOffScreen() {
        return y + HEIGHT < 0;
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
     * Draws this bullet as a small glowing cyan laser bolt using Graphics2D.
     * This method only reads state and paints; it never changes the bullet's
     * position, so the movement logic stays independently testable.
     *
     * @param g the graphics context to draw on
     */
    public void draw(Graphics2D g) {
        int px = (int) x;
        int py = (int) y;

        // Smooth edges for the rounded bolt
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Outer glow: a wider, semi-transparent halo
        Color previous = g.getColor();
        g.setColor(new Color(0, 255, 255, 90));
        g.fillRoundRect(px - 2, py - 1, WIDTH + 4, HEIGHT + 2, WIDTH + 4, WIDTH + 4);

        // Mid glow: the main cyan body
        g.setColor(new Color(0, 230, 255));
        g.fillRoundRect(px, py, WIDTH, HEIGHT, WIDTH, WIDTH);

        // Bright core running down the centre for the "laser" highlight
        g.setColor(new Color(225, 255, 255));
        g.fillRect(px + 1, py + 1, 1, HEIGHT - 2);

        g.setColor(previous);
    }
}
