import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * @author Aarav Bora
 * @version December 10 2026
 */
class BossAttackControllerTest {

    @Test
    void phaseOneFiresOneAimedShotAfterOneAndAHalfSeconds() {
        FakeClock clock = new FakeClock();
        Boss boss = new Boss(100, 50);
        BossAttackController controller = new BossAttackController(clock);

        assertTrue(controller.update(boss, 195, 500, 0).getBullets().isEmpty());
        clock.now = BossAttackController.PHASE_ONE_INTERVAL_MILLIS - 1;
        assertTrue(controller.update(boss, 195, 500, 0).getBullets().isEmpty());

        clock.now++;
        List<EnemyBullet> bullets =
                controller.update(boss, 195, 500, 0).getBullets();
        assertEquals(1, bullets.size());
        double startX = bullets.get(0).getX();
        double startY = bullets.get(0).getY();
        bullets.get(0).step();
        assertEquals(startX, bullets.get(0).getX(), 0.001);
        assertTrue(bullets.get(0).getY() > startY);
    }

    @Test
    void phaseTwoFiresFiveSpreadShotsEverySecond() {
        FakeClock clock = new FakeClock();
        Boss boss = new Boss(100, 50);
        BossAttackController controller = new BossAttackController(clock);
        controller.update(boss, 195, 500, 0);
        damageToHealth(boss, 210);
        controller.update(boss, 195, 500, 0);

        clock.now = BossAttackController.PHASE_TWO_INTERVAL_MILLIS - 1;
        assertTrue(controller.update(boss, 195, 500, 0).getBullets().isEmpty());
        clock.now++;
        List<EnemyBullet> bullets =
                controller.update(boss, 195, 500, 0).getBullets();

        assertEquals(5, bullets.size());
        double originX = bullets.get(0).getX();
        for (EnemyBullet bullet : bullets) {
            bullet.step();
        }
        double minX = bullets.stream().mapToDouble(EnemyBullet::getX).min().getAsDouble();
        double maxX = bullets.stream().mapToDouble(EnemyBullet::getX).max().getAsDouble();
        assertTrue(minX < originX);
        assertTrue(maxX > originX);
    }

    @Test
    void phaseThreeUsesFasterSpreadAndSummonsAtFiveSecondIntervalsWithCap() {
        FakeClock clock = new FakeClock();
        Boss boss = new Boss(100, 50);
        BossAttackController controller = new BossAttackController(clock);
        damageToHealth(boss, 90);

        assertTrue(controller.update(boss, 195, 500, 0).getBullets().isEmpty());
        clock.now = BossAttackController.PHASE_THREE_INTERVAL_MILLIS - 1;
        BossAttackController.Update beforeAttack =
                controller.update(boss, 195, 500, 0);
        assertTrue(beforeAttack.getBullets().isEmpty());
        assertFalse(beforeAttack.shouldSummonChaser());

        clock.now++;
        assertEquals(5, controller.update(boss, 195, 500, 0)
                .getBullets().size());

        clock.now = BossAttackController.SUMMON_INTERVAL_MILLIS - 1;
        assertFalse(controller.update(boss, 195, 500, 0).shouldSummonChaser());
        clock.now++;
        assertTrue(controller.update(boss, 195, 500, 1).shouldSummonChaser());

        clock.now += BossAttackController.SUMMON_INTERVAL_MILLIS;
        assertFalse(controller.update(boss, 195, 500,
                BossAttackController.MAX_SUMMONED_ENEMIES)
                .shouldSummonChaser());
        assertTrue(controller.update(boss, 195, 500, 1)
                .shouldSummonChaser());
    }

    @Test
    void bossProjectileUsesPlayerHitAndHealthMechanics() {
        Player player = new Player();
        List<EnemyBullet> bullets = new ArrayList<>();
        bullets.add(new EnemyBullet(player.getX(), player.getY()));
        GameState state = new GameState();

        int hits = Collision.countBulletsVsPlayer(bullets, player);
        for (int i = 0; i < hits; i++) {
            state.applyBulletHit();
        }

        assertEquals(1, hits);
        assertEquals(GameState.MAX_HEALTH - GameState.BULLET_DAMAGE,
                state.getHealth());
        assertTrue(bullets.isEmpty());
    }

    private static void damageToHealth(Boss boss, int targetHealth) {
        while (boss.getHealth() > targetHealth) {
            boss.takeBulletHit();
        }
    }

    private static final class FakeClock implements BossAttackController.Clock {
        private long now;

        @Override
        public long millis() {
            return now;
        }
    }
}
