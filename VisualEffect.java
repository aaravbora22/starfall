import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Short-lived visual effects advanced by the game loop.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
final class VisualEffect {

    enum Type {
        ENEMY_DESTRUCTION,
        HEALTH_PICKUP,
        CRYSTAL_PICKUP
    }

    private static final int PARTICLE_COUNT = 8;
    private static final int LIFETIME_TICKS = 16;

    private final double x;
    private final double y;
    private final Color color;
    private int age;

    VisualEffect(double x, double y, Type type) {
        this.x = x;
        this.y = y;
        switch (type) {
            case ENEMY_DESTRUCTION:
                color = new Color(255, 145, 75);
                break;
            case HEALTH_PICKUP:
                color = new Color(110, 255, 150);
                break;
            case CRYSTAL_PICKUP:
                color = new Color(100, 220, 255);
                break;
            default:
                throw new IllegalArgumentException("Unknown visual effect type: " + type);
        }
    }

    void update() {
        age++;
    }

    boolean isExpired() {
        return age >= LIFETIME_TICKS;
    }

    void draw(Graphics2D g) {
        float progress = Math.min(1f, (float) age / LIFETIME_TICKS);
        float alpha = 1f - progress;
        Graphics2D graphics = (Graphics2D) g.create();
        graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        graphics.setComposite(AlphaComposite.SrcOver.derive(alpha));
        graphics.setColor(color);
        graphics.setStroke(new BasicStroke(1.5f));

        int ringRadius = 3 + (int) (progress * 15);
        int centerX = (int) Math.round(x);
        int centerY = (int) Math.round(y);
        graphics.drawOval(centerX - ringRadius, centerY - ringRadius,
                ringRadius * 2, ringRadius * 2);

        for (int i = 0; i < PARTICLE_COUNT; i++) {
            double angle = Math.PI * 2 * i / PARTICLE_COUNT;
            double distance = progress * (12 + (i % 3) * 3);
            int particleX = (int) Math.round(centerX + Math.cos(angle) * distance);
            int particleY = (int) Math.round(centerY + Math.sin(angle) * distance);
            graphics.fillOval(particleX - 2, particleY - 2, 4, 4);
        }
        graphics.dispose();
    }
}
