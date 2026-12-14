import java.awt.*;

/**
 * Final-level boss with independently testable movement, health, and phase
 * rules. Rendering is confined to {@link #draw(Graphics2D, double, double,
 * int, int)}.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public class Boss implements Sprite {

    public static final int MAX_HEALTH = 300;
    public static final int BULLET_DAMAGE = 10;

    private static final int WIDTH = 190;
    private static final int HEIGHT = 105;
    private static final double SPEED = 1.8;

    public enum Phase {
        PHASE_1,
        PHASE_2,
        PHASE_3
    }

    private double x;
    private final double y;
    private final double speed;
    private int direction = 1;
    private int health = MAX_HEALTH;
    private int animationStep;
    private int damageFlashTicks;

    public Boss(double startX, double startY) {
        this(startX, startY, SPEED);
    }

    public Boss(double startX, double startY, double speed) {
        this.x = startX;
        this.y = startY;
        this.speed = speed;
    }

    /**
     * Moves the boss horizontally and reverses it at the screen edges.
     *
     * @param areaWidth width of the play area
     */
    public void update(int areaWidth) {
        animationStep++;
        if (damageFlashTicks > 0) {
            damageFlashTicks--;
        }
        if (areaWidth <= 0) {
            return;
        }
        double maxX = Math.max(0, areaWidth - WIDTH);
        if (x > maxX) {
            x = maxX;
            direction = -1;
        }
        x += direction * getCurrentSpeed();
        if (x <= 0) {
            x = 0;
            direction = 1;
        } else if (x >= maxX) {
            x = maxX;
            direction = -1;
        }
    }

    /**
     * Applies one player-bullet hit.
     *
     * @return true only when this hit defeats the boss
     */
    public boolean takeBulletHit() {
        if (isDefeated()) {
            return false;
        }
        health = Math.max(0, health - BULLET_DAMAGE);
        damageFlashTicks = 6;
        return isDefeated();
    }

    public Phase getPhase() {
        if (health > MAX_HEALTH * 0.70) {
            return Phase.PHASE_1;
        }
        if (health > MAX_HEALTH * 0.30) {
            return Phase.PHASE_2;
        }
        return Phase.PHASE_3;
    }

    public int getHealth() {
        return health;
    }

    public boolean isDefeated() {
        return health == 0;
    }

    public double getCurrentSpeed() {
        return getPhase() == Phase.PHASE_3 ? speed * 1.5 : speed;
    }

    public static int getBossWidth() {
        return WIDTH;
    }

    public static int getBossHeight() {
        return HEIGHT;
    }

    public static double getSpeed() {
        return SPEED;
    }

    @Override
    public double getX() {
        return x;
    }

    @Override
    public double getY() {
        return y;
    }

    @Override
    public void draw(Graphics2D g, double xx, double yy, int frameW, int frameH) {
        int px = (int) Math.round(xx);
        int py = (int) Math.round(yy);
        Graphics2D graphics = (Graphics2D) g.create();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        Boss.Phase phase = getPhase();
        boolean flashing = damageFlashTicks > 0 && damageFlashTicks % 2 == 0;
        double pulse = 0.5 + 0.5 * Math.sin(animationStep * 0.18);
        int glowAlpha = 90 + (int) (pulse * 115);
        int glowSize = 3 + (int) (pulse * 6);
        Color glowColor = phase == Phase.PHASE_1
                ? new Color(65, 175, 255) : phase == Phase.PHASE_2
                ? new Color(255, 160, 45) : new Color(255, 55, 125);
        if (flashing) {
            glowColor = Color.WHITE;
            glowAlpha = 235;
        }
        graphics.setColor(new Color(glowColor.getRed(), glowColor.getGreen(),
                glowColor.getBlue(), glowAlpha));
        graphics.fillOval(px + 43 - glowSize, py + 18 - glowSize,
                WIDTH - 86 + glowSize * 2, HEIGHT - 25 + glowSize * 2);

        Polygon wings = new Polygon(
                new int[] {px + 95, px + WIDTH - 5, px + WIDTH - 28, px + WIDTH - 65,
                        px + WIDTH - 75, px + 115, px + 95, px + 75,
                        px + 65, px + 28, px + 5},
                new int[] {py + 4, py + 36, py + 68, py + 78, py + 96,
                        py + 85, py + HEIGHT, py + 85, py + 96, py + 78, py + 36},
                11);
        graphics.setPaint(new GradientPaint(px, py,
                flashing ? new Color(255, 255, 255) : new Color(120, 25, 70),
                px + WIDTH, py + HEIGHT,
                flashing ? new Color(220, 235, 255) : new Color(35, 18, 60)));
        graphics.fillPolygon(wings);
        graphics.setColor(flashing ? Color.WHITE : new Color(255, 100, 160));
        graphics.setStroke(new BasicStroke(3f));
        graphics.drawPolygon(wings);

        graphics.setColor(flashing ? Color.WHITE : new Color(255, 80, 120));
        graphics.fillRoundRect(px + 21, py + 34, 37, 13, 8, 8);
        graphics.fillRoundRect(px + WIDTH - 58, py + 34, 37, 13, 8, 8);
        graphics.setColor(flashing ? Color.WHITE : new Color(255, 210, 230));
        graphics.fillOval(px + 33, py + 37, 11, 7);
        graphics.fillOval(px + WIDTH - 48, py + 37, 11, 7);

        Polygon core = new Polygon(
                new int[] {px + WIDTH / 2, px + WIDTH / 2 + 34,
                        px + WIDTH / 2 + 22, px + WIDTH / 2,
                        px + WIDTH / 2 - 22, px + WIDTH / 2 - 34},
                new int[] {py + 13, py + 43, py + 77, py + 95,
                        py + 77, py + 43},
                6);
        graphics.setPaint(new GradientPaint(px + WIDTH / 2f, py + 15,
                flashing ? Color.WHITE : new Color(255, 225, 100),
                px + WIDTH / 2f, py + 95,
                flashing ? new Color(225, 240, 255) : new Color(255, 65, 80)));
        graphics.fillPolygon(core);
        graphics.setColor(flashing ? Color.WHITE : new Color(255, 235, 185));
        graphics.drawPolygon(core);
        graphics.setColor(flashing ? Color.WHITE : new Color(255, 250, 220));
        graphics.fillOval(px + WIDTH / 2 - 12, py + 42, 24, 24);
        graphics.dispose();
    }
}
