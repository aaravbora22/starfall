import java.awt.*;
import java.util.Random;

/**
 * Asteroid class
 * A stationary rocky obstacle that floats in the play area. The player cannot
 * fly through it (movement is blocked), and both player and enemy bullets are
 * absorbed on contact. Unlike enemies, an asteroid is never destroyed.
 *
 * The class is split into two clearly separated halves, mirroring the rest of
 * the project's design so the collision rules can be unit-tested with JUnit
 * without ever creating a Graphics context:
 * <ul>
 *   <li>Pure logic: the position/size accessors ({@link #getX()},
 *       {@link #getY()}, {@link #getWidth()}, {@link #getHeight()}) plus the
 *       bounding-box helpers used by {@link Collision}. These read only plain
 *       numbers. The collision box is an axis-aligned rectangle, so a test can
 *       build an asteroid at a known position and assert overlap results.</li>
 *   <li>Rendering: {@link #draw(Graphics2D, double, double, int, int)} paints
 *       an irregular, cratered rock using Graphics2D polygons. It never mutates
 *       any state, so drawing and collision stay independent.</li>
 * </ul>
 *
 * The jagged outline and craters are generated once in the constructor from a
 * fixed pseudo-random seed derived from the asteroid's position. This keeps the
 * rock's silhouette stable across frames (no flicker) while still making each
 * asteroid look distinct.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class Asteroid implements Sprite {

    // Default collision size (square bounding box) used by the spawn code.
    public static final int DEFAULT_SIZE = 70;

    // Position of the asteroid (top-left of its bounding box). Stationary for
    // now, but kept as fields so drifting motion can be added in a later step.
    private final double x;
    private final double y;

    // Bounding-box dimensions.
    private final int width;
    private final int height;

    // Precomputed irregular outline, stored as offsets inside the bounding box.
    private final int[] polyX;
    private final int[] polyY;

    // Precomputed craters, each an {offsetX, offsetY, craterWidth, craterHeight}.
    private final int[][] craters;

    // Number of points used to approximate the jagged outline.
    private static final int NUM_VERTICES = 12;

    /**
     * Creates a stationary asteroid with the default size at the given position.
     *
     * @param startX the x position of the top-left of the bounding box
     * @param startY the y position of the top-left of the bounding box
     */
    public Asteroid(double startX, double startY) {
        this(startX, startY, DEFAULT_SIZE, DEFAULT_SIZE);
    }

    /**
     * Creates a stationary asteroid of the given size at the given position.
     *
     * @param startX    the x position of the top-left of the bounding box
     * @param startY    the y position of the top-left of the bounding box
     * @param boxWidth  the width of the collision bounding box
     * @param boxHeight the height of the collision bounding box
     */
    public Asteroid(double startX, double startY, int boxWidth, int boxHeight) {
        this.x = startX;
        this.y = startY;
        this.width = boxWidth;
        this.height = boxHeight;

        // A stable per-asteroid seed (derived from position, not Math.random)
        // so the generated silhouette never changes between frames.
        Random rand = new Random(31L * (long) startX + 131L * (long) startY + 7L);

        // Build the irregular outline: an ellipse whose radius wobbles randomly
        // around each vertex, giving a lumpy rock rather than a plain circle.
        this.polyX = new int[NUM_VERTICES];
        this.polyY = new int[NUM_VERTICES];
        double centerX = width / 2.0;
        double centerY = height / 2.0;
        for (int i = 0; i < NUM_VERTICES; i++) {
            double angle = 2.0 * Math.PI * i / NUM_VERTICES;
            // Radius factor between ~0.62 and ~1.0 of the half-extent.
            double factor = 0.62 + rand.nextDouble() * 0.38;
            double rx = centerX * factor;
            double ry = centerY * factor;
            polyX[i] = (int) Math.round(centerX + Math.cos(angle) * rx);
            polyY[i] = (int) Math.round(centerY + Math.sin(angle) * ry);
        }

        // Scatter a few craters across the upper interior of the rock.
        int craterCount = 3 + rand.nextInt(2);
        this.craters = new int[craterCount][4];
        for (int i = 0; i < craterCount; i++) {
            int cw = 6 + rand.nextInt(10);
            int ch = 5 + rand.nextInt(8);
            int cx = (int) (centerX * 0.4) + rand.nextInt(Math.max(1, (int) (centerX * 0.9) - cw));
            int cy = (int) (centerY * 0.4) + rand.nextInt(Math.max(1, (int) (centerY * 0.9) - ch));
            craters[i] = new int[] {cx, cy, cw, ch};
        }
    }

    // --- Pure logic: collision-box accessors (no rendering, testable) ---

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    /**
     * @return the width of the asteroid's collision bounding box
     */
    public int getWidth() {
        return width;
    }

    /**
     * @return the height of the asteroid's collision bounding box
     */
    public int getHeight() {
        return height;
    }

    // --- Rendering logic (kept separate from the collision logic above) ---

    /**
     * Paints this asteroid as an irregular, cratered rock using Graphics2D.
     * The shape (outline + craters) was precomputed in the constructor, so this
     * method only reads state and draws; it never changes the position.
     *
     * @param g       the graphics context to draw on
     * @param xx      the x position of the top-left of the bounding box
     * @param yy      the y position of the top-left of the bounding box
     * @param frameW  the width of the play area (unused for asteroids)
     * @param frameH  the height of the play area (unused for asteroids)
     */
    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        int px = (int) Math.round(xx);
        int py = (int) Math.round(yy);

        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Translate the stored outline into screen coordinates.
        int[] sx = new int[polyX.length];
        int[] sy = new int[polyY.length];
        for (int i = 0; i < polyX.length; i++) {
            sx[i] = px + polyX[i];
            sy[i] = py + polyY[i];
        }
        Polygon rock = new Polygon(sx, sy, sx.length);

        // Body: a grey gradient so the rock reads as solid stone.
        GradientPaint surface = new GradientPaint(
                px, py, new Color(150, 145, 140),
                px + width, py + height, new Color(70, 66, 64));
        g.setPaint(surface);
        g.fill(rock);

        // Rocky outline for definition.
        g.setColor(new Color(40, 38, 36));
        g.draw(rock);

        // Craters: dark depressions with a subtle lighter rim on the upper edge.
        for (int[] c : craters) {
            int cx = px + c[0];
            int cy = py + c[1];
            int cw = c[2];
            int ch = c[3];

            g.setColor(new Color(45, 42, 40));
            g.fillOval(cx, cy, cw, ch);

            // Highlight rim (top-left lit, bottom-right shadowed) for depth.
            g.setColor(new Color(180, 176, 172, 160));
            g.drawArc(cx, cy, cw, ch, 90, 180);
            g.setColor(new Color(30, 28, 26, 160));
            g.drawArc(cx, cy, cw, ch, -90, 180);
        }

        if (aa != null) {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
        }
    }
}
