/**
 * PlayerMovement class
 * Pure game-logic class (no AWT/Swing dependencies) that tracks the
 * player's position and the four movement directions. It converts the
 * currently held direction keys into a per-tick velocity and applies it
 * to the position. Diagonal movement is normalized so moving diagonally
 * is not faster than moving along a single axis.
 *
 * Keeping this logic separate from the rendering code in Player lets us
 * unit-test the movement behavior directly with JUnit later.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class PlayerMovement {

    // Current position of the ship (top-left of its bounding box)
    private double x;
    private double y;

    // Distance the ship travels in one tick along a single axis
    private final double speed;

    // Which movement directions are currently held down
    private boolean up;
    private boolean down;
    private boolean left;
    private boolean right;

    // Square root of 2, used to normalize diagonal movement
    private static final double DIAGONAL_FACTOR = Math.sqrt(2.0);

    // Width and height of the ship's bounding box, used for clamping
    private int shipWidth;
    private int shipHeight;

    // Width and height of the playable area (the screen), used for clamping
    private int areaWidth;
    private int areaHeight;

    // Stationary obstacles (asteroids) the ship must not pass through. Held as
    // a list of plain collision boxes so the movement logic stays free of any
    // rendering concerns and can be tested with a simple list of rectangles.
    private java.util.List<Asteroid> obstacles = new java.util.ArrayList<>();

    /**
     * Creates a movement model for the player.
     *
     * @param startX the initial x position
     * @param startY the initial y position
     * @param speed  the number of pixels to move per tick along one axis
     */
    public PlayerMovement(double startX, double startY, double speed) {
        this.x = startX;
        this.y = startY;
        this.speed = speed;
    }

    // --- Direction setters, called by the keyboard input layer ---

    public void setUp(boolean active) {
        this.up = active;
    }

    public void setDown(boolean active) {
        this.down = active;
    }

    public void setLeft(boolean active) {
        this.left = active;
    }

    public void setRight(boolean active) {
        this.right = active;
    }

    // --- Direction getters, useful for tests ---

    public boolean isUp() {
        return up;
    }

    public boolean isDown() {
        return down;
    }

    public boolean isLeft() {
        return left;
    }

    public boolean isRight() {
        return right;
    }

    /**
     * Computes the horizontal distance the ship should move this tick.
     * The result is normalized so that diagonal movement travels the
     * same distance as straight movement.
     *
     * @return the x component of the velocity for this tick
     */
    public double getVelocityX() {
        double dx = (right ? 1 : 0) - (left ? 1 : 0);
        double dy = getVelocityYRaw();
        if (dx != 0 && dy != 0) {
            dx = dx / DIAGONAL_FACTOR;
        }
        return dx * speed;
    }

    /**
     * Computes the vertical distance the ship should move this tick.
     * Positive values move down, negative values move up. The result is
     * normalized so that diagonal movement travels the same distance as
     * straight movement.
     *
     * @return the y component of the velocity for this tick
     */
    public double getVelocityY() {
        double dy = getVelocityYRaw();
        double dx = (right ? 1 : 0) - (left ? 1 : 0);
        if (dx != 0 && dy != 0) {
            dy = dy / DIAGONAL_FACTOR;
        }
        return dy * speed;
    }

    // Raw (unnormalized) vertical direction: -1 up, +1 down, 0 none.
    private double getVelocityYRaw() {
        return (down ? 1 : 0) - (up ? 1 : 0);
    }

    /**
     * Sets the dimensions of the ship and the playable area so that the
     * ship can be clamped to remain fully on screen. This is called once
     * when the frame size becomes known (and again if the window is resized).
     *
     * @param shipWidth  the width of the ship's bounding box
     * @param shipHeight the height of the ship's bounding box
     * @param areaWidth  the width of the playable area (screen)
     * @param areaHeight the height of the playable area (screen)
     */
    public void setBounds(int shipWidth, int shipHeight, int areaWidth, int areaHeight) {
        this.shipWidth = shipWidth;
        this.shipHeight = shipHeight;
        this.areaWidth = areaWidth;
        this.areaHeight = areaHeight;
        // Re-apply the boundaries immediately in case the new area would
        // leave the ship partially off-screen.
        this.x = clampX(this.x);
        this.y = clampY(this.y);
    }

    /**
     * Registers the stationary obstacles the ship must avoid. The list is held
     * by reference, so asteroids added after this call are still respected.
     * Passing {@code null} clears the obstacles.
     *
     * @param obstacles the current asteroids in the play area
     */
    public void setObstacles(java.util.List<Asteroid> obstacles) {
        this.obstacles = (obstacles != null) ? obstacles : new java.util.ArrayList<>();
    }

    /**
     * Advances the ship's position by one tick using the current direction
     * keys. Movement is resolved axis-by-axis (horizontal first, then vertical)
     * so that the ship slides along an obstacle instead of sticking to it: if a
     * proposed move on one axis would overlap an obstacle, only that axis is
     * blocked while the other axis still applies. After each axis the position
     * is clamped to stay inside the playable area.
     */
    public void step() {
        // Horizontal move: apply only if the resulting box is clear of rocks.
        double proposedX = clampX(this.x + getVelocityX());
        if (!collidesWithObstacle(proposedX, this.y)) {
            this.x = proposedX;
        } else {
            this.x = clampX(this.x);
        }
        // Vertical move: evaluated against the (possibly updated) x position.
        double proposedY = clampY(this.y + getVelocityY());
        if (!collidesWithObstacle(this.x, proposedY)) {
            this.y = proposedY;
        } else {
            this.y = clampY(this.y);
        }
    }

    /**
     * Reports whether a ship bounding box at the given top-left position would
     * overlap any registered obstacle. Touching exactly at an edge is not a
     * collision (see {@link Collision#overlaps}).
     *
     * @param testX the candidate left edge of the ship
     * @param testY the candidate top edge of the ship
     * @return true if the box overlaps at least one obstacle
     */
    public boolean collidesWithObstacle(double testX, double testY) {
        for (Asteroid a : obstacles) {
            if (Collision.overlaps(testX, testY, shipWidth, shipHeight,
                    a.getX(), a.getY(), a.getWidth(), a.getHeight())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Restricts a horizontal position so the ship's bounding box stays
     * within the left and right edges of the playable area. Returns the
     * value unchanged if no bounds have been configured yet.
     *
     * @param value the desired x position (left edge of the ship)
     * @return the clamped x position
     */
    public double clampX(double value) {
        if (areaWidth <= 0) {
            return value;
        }
        double minX = 0;
        double maxX = areaWidth - shipWidth;
        return Math.max(minX, Math.min(maxX, value));
    }

    /**
     * Restricts a vertical position so the ship's bounding box stays
     * within the top and bottom edges of the playable area. Returns the
     * value unchanged if no bounds have been configured yet.
     *
     * @param value the desired y position (top edge of the ship)
     * @return the clamped y position
     */
    public double clampY(double value) {
        if (areaHeight <= 0) {
            return value;
        }
        double minY = 0;
        double maxY = areaHeight - shipHeight;
        return Math.max(minY, Math.min(maxY, value));
    }

    // --- Position accessors ---

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    /**
     * Places the ship at an absolute position. Used to seed the starting
     * location once the frame size is known.
     *
     * @param x the new x position
     * @param y the new y position
     */
    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double getSpeed() {
        return speed;
    }
}
