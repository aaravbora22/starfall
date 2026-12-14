import java.awt.*;

/**
 * ChaseEnemy class
 * The second enemy type. Unlike the {@link PatrolEnemy}, this ship continuously
 * homes in on the player's current position every tick. It moves slightly slower
 * than the player so that a skilled player can outrun it, but it never stops
 * pursuing. It does NOT shoot bullets.
 *
 * All game logic (movement toward the player) is kept in pure, testable methods
 * that operate on plain doubles, while the only rendering code lives in
 * {@link #draw(Graphics2D, double, double, int, int)} at the bottom of the file.
 * This separation allows unit-testing with JUnit without a Graphics context:
 * <ul>
 *   <li>{@link #stepMovement(double, double)} advances the enemy one tick toward
 *       the given player position. The movement vector is normalised so the
 *       speed is identical regardless of the direction of travel.</li>
 *   <li>{@link #update(double, double)} is the single entry point the game loop
 *       should call each frame.</li>
 * </ul>
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class ChaseEnemy implements Sprite {

    // Size of the chase ship's bounding box
    private static final int SHIP_WIDTH = 40;
    private static final int SHIP_HEIGHT = 40;

    // Pixels the ship travels each tick, slightly slower than the player's 5.0
    private static final double SPEED = 4.0;

    // Per-instance speed; the default constructor retains the original value.
    private final double movementSpeed;

    // Position of the ship (top-left of its bounding box)
    private double x;
    private double y;

    // Animation tracker for a pulsing glow effect
    private int animationStep = 0;
    private double rotationAngle;

    /**
     * Creates a chase enemy at the given starting position.
     *
     * @param startX the initial x position (left edge of the ship)
     * @param startY the initial y position (top edge of the ship)
     */
    public ChaseEnemy(double startX, double startY) {
        this(startX, startY, SPEED);
    }

    /**
     * Creates a chase enemy with a level-specific movement speed.
     *
     * @param startX       the initial x position
     * @param startY       the initial y position
     * @param movementSpeed pixels moved per tick
     */
    public ChaseEnemy(double startX, double startY, double movementSpeed) {
        this.x = startX;
        this.y = startY;
        this.movementSpeed = movementSpeed;
    }

    // --- Pure movement logic (no rendering, fully testable) ---

    /**
     * Advances the ship one tick directly toward the supplied player position.
     * The direction vector is normalised (divided by its magnitude) before
     * scaling by the configured {@link #movementSpeed}, so the actual speed is
     * the same in every direction, including diagonals. If the enemy is already
     * exactly on top of the target, no movement occurs.
     *
     * @param playerX the x coordinate to home in on (player's left edge)
     * @param playerY the y coordinate to home in on (player's top edge)
     */
    public void stepMovement(double playerX, double playerY) {
        // Aim at the centre of the player's bounding box
        double targetCenterX = playerX + Player.getShipWidth() / 2.0;
        double targetCenterY = playerY + Player.getShipHeight() / 2.0;

        // This ship's centre
        double myCenterX = x + SHIP_WIDTH / 2.0;
        double myCenterY = y + SHIP_HEIGHT / 2.0;

        double dx = targetCenterX - myCenterX;
        double dy = targetCenterY - myCenterY;
        double dist = Math.sqrt(dx * dx + dy * dy);

        // Already at the target — no movement needed
        if (dist == 0) {
            return;
        }

        // Normalise the direction vector then scale by SPEED
        double nx = dx / dist;
        double ny = dy / dist;

        if (movementSpeed != 0) {
            rotationAngle = Math.atan2(-nx, ny);
        }
        this.x += nx * movementSpeed;
        this.y += ny * movementSpeed;
    }

    /**
     * Advances the whole enemy by one tick. This is the single entry point the
     * game loop should call each frame.
     *
     * @param playerX the player's current x position
     * @param playerY the player's current y position
     */
    public void update(double playerX, double playerY) {
        stepMovement(playerX, playerY);
        animationStep++;
    }

    // --- Accessors ---

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    /**
     * @return the width of the chase ship's bounding box in pixels
     */
    public static int getShipWidth() {
        return SHIP_WIDTH;
    }

    /**
     * @return the height of the chase ship's bounding box in pixels
     */
    public static int getShipHeight() {
        return SHIP_HEIGHT;
    }

    /**
     * @return the speed in pixels per tick
     */
    public static double getSpeed() {
        return SPEED;
    }

    public double getMovementSpeed() {
        return movementSpeed;
    }

    // --- Rendering logic (kept separate from the movement above) ---

    /**
     * Draws the chase enemy as a forward-pointing, blue-violet diamond with
     * side fins and a pulsing energy core. It uses the same flat-polygon
     * "art style" as the player and patrol enemies (body + wings + oval
     * cockpit + glow) but has a diamond silhouette and cool hostile tones
     * so it reads as a different enemy type at a glance.
     *
     * This method only reads state and paints; it never mutates the position,
     * keeping the logic above testable in isolation.
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        int px = (int) xx;
        int py = (int) yy;
        Graphics2D graphics = (Graphics2D) g.create();
        graphics.rotate(rotationAngle, xx + SHIP_WIDTH / 2.0,
                yy + SHIP_HEIGHT / 2.0);

        // Enable smooth drawing
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Side fins (drawn first so the body overlaps them)
        graphics.setColor(new Color(90, 70, 180));
        Polygon leftFin = new Polygon(
                new int[] {px + 6, px - 4, px + 14},
                new int[] {py + SHIP_HEIGHT / 2, py + SHIP_HEIGHT / 2 - 8, py + SHIP_HEIGHT / 2 + 12},
                3);
        Polygon rightFin = new Polygon(
                new int[] {px + SHIP_WIDTH - 6, px + SHIP_WIDTH + 4, px + SHIP_WIDTH - 14},
                new int[] {py + SHIP_HEIGHT / 2, py + SHIP_HEIGHT / 2 - 8, py + SHIP_HEIGHT / 2 + 12},
                3);
        graphics.fill(leftFin);
        graphics.fill(rightFin);

        // Engine glow at the top (the ship faces the player, thrusters at top)
        int glow = 5 + (animationStep % 4) * 2;
        graphics.setColor(new Color(130, 100, 255));
        graphics.fillRect(px + SHIP_WIDTH / 2 - 6, py - glow, 12, glow);

        // Main body - diamond shape pointing toward the player
        graphics.setColor(new Color(110, 80, 200));
        Polygon body = new Polygon(
                new int[] {px + SHIP_WIDTH / 2, px + SHIP_WIDTH - 4, px + SHIP_WIDTH / 2, px + 4},
                new int[] {py + SHIP_HEIGHT, py + SHIP_HEIGHT / 2, py, py + SHIP_HEIGHT / 2},
                4);
        graphics.fill(body);
        graphics.setColor(new Color(60, 40, 130));
        graphics.draw(body);

        // Pulsing energy core near the wide (bottom) end
        int pulse = 8 + (animationStep % 3) * 2;
        graphics.setColor(new Color(200, 180, 255));
        graphics.fillOval(px + SHIP_WIDTH / 2 - pulse / 2,
                py + SHIP_HEIGHT / 2 - pulse / 2, pulse, pulse);
        graphics.setColor(new Color(80, 50, 160));
        graphics.drawOval(px + SHIP_WIDTH / 2 - pulse / 2,
                py + SHIP_HEIGHT / 2 - pulse / 2, pulse, pulse);
        graphics.dispose();
    }
}
