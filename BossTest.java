import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * @author Aarav Bora
 * @version December 10 2026
 */
class BossTest {

    @Test
    void startsAtFullHealthInPhaseOne() {
        Boss boss = new Boss(100, 80);

        assertEquals(Boss.MAX_HEALTH, boss.getHealth());
        assertEquals(Boss.Phase.PHASE_1, boss.getPhase());
        assertFalse(boss.isDefeated());
    }

    @Test
    void changesPhasesAtTheHealthThresholds() {
        Boss boss = new Boss(100, 80);

        for (int i = 0; i < 9; i++) {
            boss.takeBulletHit();
        }
        assertEquals(210, boss.getHealth());
        assertEquals(Boss.Phase.PHASE_2, boss.getPhase());

        for (int i = 0; i < 12; i++) {
            boss.takeBulletHit();
        }
        assertEquals(90, boss.getHealth());
        assertEquals(Boss.Phase.PHASE_3, boss.getPhase());
    }

    @Test
    void lethalHitsClampHealthAndOnlyDefeatTheBossOnce() {
        Boss boss = new Boss(100, 80);

        for (int i = 0; i < 29; i++) {
            assertFalse(boss.takeBulletHit());
        }
        assertEquals(10, boss.getHealth());
        assertTrue(boss.takeBulletHit());
        assertEquals(0, boss.getHealth());
        assertTrue(boss.isDefeated());
        assertFalse(boss.takeBulletHit());
        assertEquals(0, boss.getHealth());
    }

    @Test
    void playerBulletCollisionConsumesBulletAndDamagesBoss() {
        Boss boss = new Boss(100, 80);
        Weapon weapon = new Weapon(() -> 0L);
        weapon.getBullets().add(new Bullet(105, 85));

        assertFalse(Collision.resolvePlayerBulletsVsBoss(weapon, boss));

        assertEquals(Boss.MAX_HEALTH - Boss.BULLET_DAMAGE, boss.getHealth());
        assertEquals(0, weapon.bulletCount());
    }

    @Test
    void bossKillAwardsOneThousandPoints() {
        GameState state = new GameState();

        state.addBossKill();

        assertEquals(1000, state.getScore());
    }

    @Test
    void bossMovesHorizontallyAndStaysWithinThePlayArea() {
        Boss boss = new Boss(50, 90, 4);

        boss.update(300);
        assertEquals(54, boss.getX(), 0.001);
        assertEquals(90, boss.getY(), 0.001);

        Boss nearEdge = new Boss(109, 90, 4);
        nearEdge.update(300);
        assertEquals(300 - Boss.getBossWidth(), nearEdge.getX(), 0.001);
        nearEdge.update(300);
        assertEquals(300 - Boss.getBossWidth() - 4, nearEdge.getX(), 0.001);
    }

    @Test
    void bossMovementSpeedIncreasesInPhaseThree() {
        Boss boss = new Boss(50, 90);

        assertEquals(Boss.getSpeed(), boss.getCurrentSpeed(), 0.001);
        for (int i = 0; i < 21; i++) {
            boss.takeBulletHit();
        }

        assertEquals(Boss.Phase.PHASE_3, boss.getPhase());
        assertEquals(Boss.getSpeed() * 1.5, boss.getCurrentSpeed(), 0.001);
    }
}
