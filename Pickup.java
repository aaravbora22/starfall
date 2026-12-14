import java.awt.*;

/**
 * Pickup class
 * A collectible item that sits at a fixed position in the play area until the
 * player touches it. There are two kinds (see {@link Type}):
 * <ul>
 *   <li>{@link Type#HEALTH} — a green medical kit that restores health.</li>
 *   <li>{@link Type#CRYSTAL} — a glowing blue energy crystal that awards score.</li>
 * </ul>
 *
 * Like the other game entities, the class is split into a pure-logic half and
 * a rendering half so the collection mechanics can be unit-tested with JUnit
 * without a Graphics context:
 * <ul>
 *   <li>Pure logic: the {@link #getX()}, {@link #getY()}, {@link #getType()}
 *       and size accessors define an axis-aligned bounding box used by
 *       {@link Collision} (pickup-vs-player detection) and by
 *       {@link PickupSpawner} (safe spawn placement). What effect a type has
 *       lives in {@link GameState}, not here.</li>
 *   <li>Rendering: {@link #draw(Graphics2D, double, double, int, int)} paints
 *       the item with Graphics2D. It only reads state and never mutates it.</li>
 * </ul>
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class Pickup implements Sprite {

    /** The kinds of collectible items in the game. */
    public enum Type {
        /** Green medical kit; collecting restores health. */
        HEALTH,
        /** Blue energy crystal; collecting awards score. */
        CRYSTAL
    }

    // Size of the pickup's square collision bounding box.
    private static final int SIZE = 24;

    // Fixed position (top-left of the bounding box) — items do not move.
    private final double x;
    private final double y;

    // Which kind of item this is.
    private final Type type;

    /**
     * Creates a stationary pickup of the given type at the given position.
     *
     * @param startX the x position of the top-left of the bounding box
     * @param startY the y position of the top-left of the bounding box
     * @param type   the kind of pickup
     */
    public Pickup(double startX, double startY, Type type) {
        this.x = startX;
        this.y = startY;
        this.type = type;
    }

    // --- Pure logic: collision/accessors (no rendering, testable) ---

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    /**
     * @return the kind of this pickup
     */
    public Type getType() {
        return type;
    }

    /**
     * @return the width (and height) of the pickup's collision bounding box
     */
    public static int getSize() {
        return SIZE;
    }

    // --- Rendering logic (kept separate from the collision logic above) ---

    /**
     * Paints this pickup: a green medical kit with a white cross for health,
     * or a faceted, glowing blue diamond for a crystal. This method only reads
     * state and draws; it never changes the pickup's position or type.
     *
     * @param g      the graphics context to draw on
     * @param xx     the x position of the top-left of the bounding box
     * @param yy     the y position of the top-left of the bounding box
     * @param frameW the width of the play area (unused for pickups)
     * @param frameH the height of the play area (unused for pickups)
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        if (type == Type.HEALTH) {
            drawMedicalKit(g, (int) Math.round(xx), (int) Math.round(yy));
        } else {
            drawCrystal(g, (int) Math.round(xx), (int) Math.round(yy));
        }
    }

    // Draws the health pickup as a green medical kit: a rounded case with a
    // handle and a white cross on the front.
    private void drawMedicalKit(Graphics2D g, int px, int py) {
        // Case body with a slight vertical gradient for a plastic look.
        g.setPaint(new GradientPaint(px, py, new Color(90, 215, 120),
                px, py + SIZE, new Color(40, 160, 75)));
        g.fillRoundRect(px, py + 3, SIZE, SIZE - 3, 6, 6);
        g.setColor(new Color(15, 95, 45));
        g.drawRoundRect(px, py + 3, SIZE, SIZE - 3, 6, 6);

        // Carry handle on the top centre.
        g.setColor(new Color(20, 120, 55));
        g.fillRoundRect(px + SIZE / 2 - 4, py, 8, 6, 4, 4);

        // White cross emblem.
        g.setColor(Color.WHITE);
        int barLength = 14;
        int barThickness = 4;
        int cx = px + SIZE / 2 - barLength / 2;
        int cy = py + 3 + (SIZE - 3) / 2 - barThickness / 2;
        g.fillRect(cx, cy, barLength, barThickness);
        g.fillRect(px + SIZE / 2 - barThickness / 2, cy - barThickness * 2,
                barThickness, barThickness * 5);
    }

    // Draws the energy crystal as a glowing blue faceted diamond.
    private void drawCrystal(Graphics2D g, int px, int py) {
        int cx = px + SIZE / 2;
        int cy = py + SIZE / 2;

        // Soft halo behind the gem for the "glow".
        g.setColor(new Color(80, 160, 255, 70));
        g.fillOval(px - 5, py - 5, SIZE + 10, SIZE + 10);
        g.setColor(new Color(120, 200, 255, 90));
        g.fillOval(px - 2, py - 2, SIZE + 4, SIZE + 4);

        // Diamond body with a blue gradient.
        Polygon gem = new Polygon(
                new int[] {cx, px + SIZE - 3, cx, px + 3},
                new int[] {py + 1, cy, py + SIZE - 1, cy},
                4);
        g.setPaint(new GradientPaint(px, py, new Color(150, 215, 255),
                px + SIZE, py + SIZE, new Color(30, 90, 220)));
        g.fill(gem);
        g.setColor(new Color(20, 60, 160));
        g.draw(gem);

        // Facet lines from the girdle to the top point.
        g.setColor(new Color(210, 240, 255, 170));
        g.drawLine(px + 3, cy, cx, py + 1);
        g.drawLine(px + SIZE - 3, cy, cx, py + 1);
        g.drawLine(px + 3, cy, px + SIZE - 3, cy);

        // Small white sparkle near the top-left facet.
        g.setColor(Color.WHITE);
        g.fillRect(cx - 5, cy - 7, 2, 2);
    }
}
