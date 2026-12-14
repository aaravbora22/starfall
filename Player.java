import java.awt.*;

/**
 * Player class
 * A sprite that draws the player's spaceship using Graphics2D shapes.
 * The spaceship is positioned at the bottom center of the screen.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */

public class Player implements Sprite {

    // Width and height of the spaceship
    private static final int SHIP_WIDTH = 60;
    private static final int SHIP_HEIGHT = 80;

    // Number of pixels the ship moves along one axis each tick
    private static final double SPEED = 5.0;

    // All position/movement state lives in a separate, testable logic object
    private final PlayerMovement movement;

    // Whether the ship's starting position has been seeded from the frame size
    private boolean initialized = false;

    // Animation tracker for the engine flicker
    private int animationStep = 0;
    private int damageFlashTicks = 0;
    private double horizontalMovement;

    public Player() {
        // Start at the origin; the real spawn point is set on the first draw
        // once the frame dimensions are known.
        this.movement = new PlayerMovement(0, 0, SPEED);
    }

    // --- Movement input, delegates to the pure-logic PlayerMovement object ---

    public void setUp(boolean active) {
        movement.setUp(active);
    }

    public void setDown(boolean active) {
        movement.setDown(active);
    }

    public void setLeft(boolean active) {
        movement.setLeft(active);
    }

    public void setRight(boolean active) {
        movement.setRight(active);
    }

    // Registers the stationary obstacles (asteroids) the ship must not fly
    // through. Delegates to the pure movement logic so collision stays separate
    // from rendering.
    public void setObstacles(java.util.List<Asteroid> obstacles) {
        movement.setObstacles(obstacles);
    }

    // Advances the ship by one tick. Called by the game loop each frame.
    public void update() {
        double previousX = movement.getX();
        movement.step();
        horizontalMovement = movement.getX() - previousX;
        animationStep++;
        if (damageFlashTicks > 0) {
            damageFlashTicks--;
        }
    }

    public void flashOnDamage() {
        damageFlashTicks = 6;
    }

    /*
     * Overrides interface draw method
     * Positions the ship at the bottom center of the frame and draws
     * the spaceship with Graphics2D: nose, body, wings, cockpit, engine.
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        // On the first frame, spawn the ship at the bottom center of the screen.
        // After that we leave the position to the movement logic so the player
        // can drive it around.
        if (!initialized) {
            // Teach the movement logic the ship size and screen size so it can
            // clamp the ship to keep it fully visible on all four edges.
            movement.setBounds(SHIP_WIDTH, SHIP_HEIGHT, frameW, frameH);
            movement.setPosition((frameW - SHIP_WIDTH) / 2.0,
                    frameH - SHIP_HEIGHT - 10);
            initialized = true;
        }

        int px = (int) movement.getX();
        int py = (int) movement.getY();
        Graphics2D graphics = (Graphics2D) g.create();
        double tilt = horizontalMovement > 0 ? Math.toRadians(7)
                : horizontalMovement < 0 ? -Math.toRadians(7) : 0;
        graphics.rotate(tilt, px + SHIP_WIDTH / 2.0, py + SHIP_HEIGHT / 2.0);
        boolean flashing = damageFlashTicks > 0 && damageFlashTicks % 2 == 0;

        // Enable smooth drawing
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Wings (drawn first so the body overlaps them)
        g.setColor(flashing ? new Color(235, 245, 255) : new Color(120, 144, 180));
        Polygon leftWing = new Polygon(
                new int[] {px + 8, px, px + 18},
                new int[] {py + 40, py + 72, py + 62},
                3);
        Polygon rightWing = new Polygon(
                new int[] {px + SHIP_WIDTH - 8, px + SHIP_WIDTH, px + SHIP_WIDTH - 18},
                new int[] {py + 40, py + 72, py + 62},
                3);
        graphics.fill(leftWing);
        graphics.fill(rightWing);

        // Engine flame flickers in both length and brightness.
        double flicker = 0.5 + 0.5 * Math.sin(animationStep * 0.65);
        int flameLength = 10 + (int) (flicker * 12);
        graphics.setColor(new Color(255, (int) (95 + flicker * 90),
                (int) (30 + flicker * 35), (int) (180 + flicker * 75)));
        Polygon flame = new Polygon(
                new int[] {px + SHIP_WIDTH / 2 - 8, px + SHIP_WIDTH / 2, px + SHIP_WIDTH / 2 + 8},
                new int[] {py + SHIP_HEIGHT - 6, py + SHIP_HEIGHT - 6 + flameLength, py + SHIP_HEIGHT - 6},
                3);
        graphics.fill(flame);
        graphics.setColor(new Color(255, 225, 140, 220));
        Polygon innerFlame = new Polygon(
                new int[] {px + SHIP_WIDTH / 2 - 4, px + SHIP_WIDTH / 2,
                        px + SHIP_WIDTH / 2 + 4},
                new int[] {py + SHIP_HEIGHT - 6, py + SHIP_HEIGHT - 6
                        + flameLength * 2 / 3, py + SHIP_HEIGHT - 6},
                3);
        graphics.fill(innerFlame);

        // Main body - sleek arrowhead pointing up
        graphics.setColor(flashing ? Color.WHITE : new Color(210, 220, 235));
        Polygon body = new Polygon(
                new int[] {px + SHIP_WIDTH / 2, px + SHIP_WIDTH - 10, px + SHIP_WIDTH - 10,
                        px + 10, px + 10},
                new int[] {py, py + 35, py + SHIP_HEIGHT - 6,
                        py + SHIP_HEIGHT - 6, py + 35},
                5);
        graphics.fill(body);
        graphics.setColor(flashing ? Color.WHITE : new Color(90, 105, 135));
        graphics.draw(body);

        // Cockpit
        graphics.setColor(flashing ? Color.WHITE : new Color(80, 200, 255));
        graphics.fillOval(px + SHIP_WIDTH / 2 - 7, py + 26, 14, 18);
        graphics.setColor(flashing ? Color.WHITE : new Color(30, 110, 160));
        graphics.drawOval(px + SHIP_WIDTH / 2 - 7, py + 26, 14, 18);
        graphics.dispose();
    }

    // Method to get x value for draw
    @Override
    public double getX() {
        return movement.getX();
    }

    // Method to get y value for draw
    @Override
    public double getY() {
        return movement.getY();
    }

    // --- Nose (front-center) accessors, used by the weapon to spawn bullets ---

    /**
     * Returns the x coordinate of the centre of the ship's nose (the top
     * point of the arrowhead). This is the horizontal line bullets should
     * be fired from.
     *
     * @return the horizontal centre of the nose in screen coordinates
     */
    public double getNoseCenterX() {
        return movement.getX() + SHIP_WIDTH / 2.0;
    }

    /**
     * Returns the y coordinate of the very tip of the ship's nose. This is
     * the vertical line bullets should emerge from.
     *
     * @return the top edge of the nose in screen coordinates
     */
    public double getNoseTopY() {
        return movement.getY();
    }

    // --- Size accessors, used by the collision logic ---

    /**
     * @return the width of the ship's bounding box in pixels
     */
    public static int getShipWidth() {
        return SHIP_WIDTH;
    }

    /**
     * @return the height of the ship's bounding box in pixels
     */
    public static int getShipHeight() {
        return SHIP_HEIGHT;
    }
}
