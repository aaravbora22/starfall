import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import org.junit.jupiter.api.Test;

/**
 * @author Aarav Bora
 * @version December 10 2026
 */
class AnimationRenderingTest {

    @Test
    void playerEngineFlameChangesAppearanceAcrossUpdates() {
        Player player = new Player();
        BufferedImage firstFrame = render(player, 300, 800);

        for (int i = 0; i < 6; i++) {
            player.update();
        }

        assertImagesDiffer(firstFrame, render(player, 300, 800));
    }

    @Test
    void playerDamageTriggersAVisibleFlash() {
        Player player = new Player();
        BufferedImage normalFrame = render(player, 300, 800);

        player.flashOnDamage();

        assertImagesDiffer(normalFrame, render(player, 300, 800));
    }

    @Test
    void patrolEngineEffectChangesAppearanceWithoutMovement() {
        PatrolEnemy enemy = new PatrolEnemy(100, 100, 1, 0, 1000, () -> 0L);
        BufferedImage firstFrame = render(enemy, 300, 300);

        for (int i = 0; i < 4; i++) {
            enemy.update(300, 300);
        }

        assertImagesDiffer(firstFrame, render(enemy, 300, 300));
    }

    @Test
    void chasingEnemyArtworkRotatesWithItsHeading() {
        ChaseEnemy enemy = new ChaseEnemy(100, 100);
        BufferedImage unrotated = renderAt(enemy, 100, 100, 300, 300);

        for (int i = 0; i < 12; i++) {
            enemy.update(400, 60);
        }

        assertImagesDiffer(unrotated, renderAt(enemy, 100, 100, 300, 300));
    }

    @Test
    void bossTakesDamageWithAVisibleFlash() {
        Boss boss = new Boss(40, 40);
        BufferedImage normalFrame = renderAt(boss, 40, 40, 300, 200);

        boss.takeBulletHit();

        assertImagesDiffer(normalFrame, renderAt(boss, 40, 40, 300, 200));
    }

    @Test
    void bossGlowPulsesAcrossGameLoopUpdates() {
        Boss boss = new Boss(40, 40);
        BufferedImage firstFrame = renderAt(boss, 40, 40, 300, 200);

        for (int i = 0; i < 8; i++) {
            boss.update(0);
        }

        assertImagesDiffer(firstFrame, renderAt(boss, 40, 40, 300, 200));
    }

    @Test
    void bossGlowColorChangesWithItsPhase() {
        Boss phaseOne = new Boss(40, 40);
        Boss phaseTwo = new Boss(40, 40);
        for (int i = 0; i < 9; i++) {
            phaseTwo.takeBulletHit();
        }
        for (int i = 0; i < 6; i++) {
            phaseOne.update(0);
            phaseTwo.update(0);
        }

        assertImagesDiffer(renderAt(phaseOne, 40, 40, 300, 200),
                renderAt(phaseTwo, 40, 40, 300, 200));
    }

    private static BufferedImage render(Sprite sprite, int width, int height) {
        return renderAt(sprite, sprite.getX(), sprite.getY(), width, height);
    }

    private static BufferedImage renderAt(Sprite sprite, double x, double y,
            int width, int height) {
        BufferedImage image = new BufferedImage(width, height,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        sprite.draw(graphics, x, y, width, height);
        graphics.dispose();
        return image;
    }

    private static void assertImagesDiffer(BufferedImage first,
            BufferedImage second) {
        boolean different = false;
        for (int y = 0; y < first.getHeight() && !different; y++) {
            for (int x = 0; x < first.getWidth(); x++) {
                if (first.getRGB(x, y) != second.getRGB(x, y)) {
                    different = true;
                    break;
                }
            }
        }
        assertTrue(different, "Expected the animation to change rendered pixels");
    }
}
