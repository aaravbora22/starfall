import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.event.KeyEvent;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.Timer;
import org.junit.jupiter.api.Test;

/**
 * @author Aarav Bora
 * @version December 10 2026
 */
class GameLogicTest {

    @Test
    void playerMovesAtConfiguredSpeedWhileDirectionIsHeld() {
        PlayerMovement movement = new PlayerMovement(100, 100, 5);
        movement.setBounds(60, 80, 800, 600);
        movement.setRight(true);

        movement.step();

        assertEquals(105, movement.getX(), 0.001);
        assertEquals(100, movement.getY(), 0.001);

        movement.setRight(false);
        movement.setUp(true);
        movement.step();

        assertEquals(105, movement.getX(), 0.001);
        assertEquals(95, movement.getY(), 0.001);
    }

    @Test
    void diagonalMovementKeepsTheConfiguredTotalSpeed() {
        PlayerMovement movement = new PlayerMovement(100, 100, 5);
        movement.setBounds(60, 80, 800, 600);
        movement.setRight(true);
        movement.setDown(true);

        movement.step();

        double deltaX = movement.getX() - 100;
        double deltaY = movement.getY() - 100;
        assertEquals(5, Math.hypot(deltaX, deltaY), 0.001);
        assertTrue(deltaX > 0);
        assertTrue(deltaY > 0);
    }

    @Test
    void playerMovementClampsTheShipAtAllScreenEdges() {
        PlayerMovement movement = new PlayerMovement(1, 1, 5);
        movement.setBounds(60, 80, 300, 200);
        movement.setLeft(true);
        movement.setUp(true);
        movement.step();

        assertEquals(0, movement.getX(), 0.001);
        assertEquals(0, movement.getY(), 0.001);

        movement.setPosition(299, 199);
        movement.setLeft(false);
        movement.setUp(false);
        movement.setRight(true);
        movement.setDown(true);
        movement.step();

        assertEquals(240, movement.getX(), 0.001);
        assertEquals(120, movement.getY(), 0.001);
    }

    @Test
    void asteroidBlocksThePlayerAndAllowsSlidingAlongItsEdge() {
        PlayerMovement movement = new PlayerMovement(0, 0, 5);
        movement.setBounds(60, 80, 300, 200);
        movement.setObstacles(Collections.singletonList(
                new Asteroid(63, 0, 20, 100)));
        movement.setRight(true);
        movement.setDown(true);

        movement.step();

        assertEquals(0, movement.getX(), 0.001);
        assertEquals(5 / Math.sqrt(2), movement.getY(), 0.001);
    }

    @Test
    void touchingAsteroidEdgesDoesNotCountAsAnOverlap() {
        PlayerMovement movement = new PlayerMovement(0, 0, 5);
        movement.setBounds(60, 80, 300, 200);
        movement.setObstacles(Collections.singletonList(
                new Asteroid(60, 0, 20, 100)));

        assertFalse(movement.collidesWithObstacle(0, 0));
    }

    @Test
    void asteroidAbsorbsAPlayerBulletWithoutBeingDestroyed() {
        Weapon weapon = new Weapon(() -> 0L);
        Bullet hit = new Bullet(105, 105);
        Bullet miss = new Bullet(300, 300);
        weapon.getBullets().add(hit);
        weapon.getBullets().add(miss);
        Asteroid asteroid = new Asteroid(100, 100);
        List<Asteroid> asteroids = new ArrayList<>();
        asteroids.add(asteroid);

        Collision.resolvePlayerBulletsVsAsteroids(weapon, asteroids);

        assertEquals(1, weapon.bulletCount());
        assertSame(miss, weapon.getBullets().get(0));
        assertEquals(1, asteroids.size());
        assertSame(asteroid, asteroids.get(0));
    }

    @Test
    void playerBulletDestroysOnlyTheEnemyItHits() {
        Weapon weapon = new Weapon(() -> 0L);
        Bullet hit = new Bullet(105, 105);
        Bullet miss = new Bullet(300, 300);
        weapon.getBullets().add(hit);
        weapon.getBullets().add(miss);
        PatrolEnemy enemy = new PatrolEnemy(100, 100, 0,
                0, 1000, () -> 0L);
        List<PatrolEnemy> enemies = new ArrayList<>();
        enemies.add(enemy);

        List<PatrolEnemy> destroyed =
                Collision.resolvePlayerBulletsVsEnemies(weapon, enemies);

        assertEquals(1, destroyed.size());
        assertSame(enemy, destroyed.get(0));
        assertEquals(1, weapon.bulletCount());
        assertSame(miss, weapon.getBullets().get(0));
    }

    @Test
    void enemyBulletsAreConsumedAndDamageThePlayerPerHit() {
        Player player = new Player();
        PatrolEnemy enemy = new PatrolEnemy(0, 0, 0, () -> 0L);
        enemy.getBullets().add(new EnemyBullet(0, 0));
        enemy.getBullets().add(new EnemyBullet(0, 0));
        GameState state = new GameState();

        int hits = Collision.countEnemyBulletsVsPlayer(
                Collections.singletonList(enemy), player);
        for (int i = 0; i < hits; i++) {
            state.applyBulletHit();
        }

        assertEquals(2, hits);
        assertEquals(80, state.getHealth());
        assertTrue(enemy.getBullets().isEmpty());
    }

    @Test
    void collectingHealthPickupRestoresHealthWithoutExceedingMaximum() {
        Player player = new Player();
        Pickup health = new Pickup(0, 0, Pickup.Type.HEALTH);
        GameState state = new GameState();
        state.applyBulletHit();

        List<Pickup> collected = Collision.findPickupsCollidingWithPlayer(
                Collections.singletonList(health), player);
        assertEquals(1, collected.size());
        assertSame(health, collected.get(0));

        state.applyHealthPickup();
        state.applyHealthPickup();

        assertEquals(GameState.MAX_HEALTH, state.getHealth());
    }

    @Test
    void collectingAnEnergyCrystalAwardsPoints() {
        Player player = new Player();
        Pickup crystal = new Pickup(0, 0, Pickup.Type.CRYSTAL);
        GameState state = new GameState();

        List<Pickup> collected = Collision.findPickupsCollidingWithPlayer(
                Collections.singletonList(crystal), player);
        for (Pickup pickup : collected) {
            if (pickup.getType() == Pickup.Type.CRYSTAL) {
                state.addCrystalPoints();
            }
        }

        assertEquals(1, collected.size());
        assertEquals(GameState.CRYSTAL_POINTS, state.getScore());
    }

    @Test
    void enemyAndChaseKillsAwardTheirDistinctScores() {
        GameState state = new GameState();

        state.addEnemyKill();
        assertEquals(GameState.ENEMY_POINTS, state.getScore());

        state.addChaseEnemyKill();
        assertEquals(GameState.ENEMY_POINTS + GameState.CHASE_ENEMY_POINTS,
                state.getScore());
    }

    @Test
    void chasingEnemyMovesTowardThePlayerAtItsConfiguredSpeed() {
        ChaseEnemy enemy = new ChaseEnemy(0, 0, 4);
        double initialDistance = distanceToPlayer(enemy, 200, 200);

        enemy.update(200, 200);

        assertEquals(4, Math.hypot(enemy.getX(), enemy.getY()), 0.001);
        assertTrue(distanceToPlayer(enemy, 200, 200) < initialDistance);
    }

    @Test
    void gameOverBeginsAtZeroHealthAndFreezesFurtherChanges() {
        GameState state = new GameState();
        for (int i = 0; i < GameState.MAX_HEALTH / GameState.BULLET_DAMAGE; i++) {
            state.applyBulletHit();
        }

        assertEquals(0, state.getHealth());
        assertTrue(state.isGameOver());

        state.applyBulletHit();
        state.applyHealthPickup();
        state.addEnemyKill();
        assertEquals(0, state.getHealth());
        assertEquals(0, state.getScore());
    }

    @Test
    void completingLevelsOneAndTwoThenLevelThreeWinsTheGame() {
        LevelProgression progression = new LevelProgression();

        assertEquals(LevelProgression.Completion.TRANSITION_STARTED,
                progression.skipLevel());
        advanceTransition(progression);
        assertEquals(2, progression.getCurrentLevel());

        assertEquals(LevelProgression.Completion.TRANSITION_STARTED,
                progression.skipLevel());
        advanceTransition(progression);
        assertEquals(3, progression.getCurrentLevel());
        assertFalse(progression.isVictory());

        assertEquals(LevelProgression.Completion.VICTORY,
                progression.completeLevel());
        assertTrue(progression.isVictory());
        assertEquals(LevelProgression.Completion.IGNORED,
                progression.skipLevel());
    }

    @Test
    void pressingRestartAfterGameOverResetsTheRunWithoutOpeningAWindow()
            throws ReflectiveOperationException {
        GamePanel panel = new GamePanel(Color.BLACK);
        Timer timer = privateField(panel, "gameTimer", Timer.class);
        timer.stop();
        try {
            GameState state = privateField(panel, "gameState", GameState.class);
            LevelProgression progression = privateField(panel,
                    "levelProgression", LevelProgression.class);
            Weapon oldWeapon = privateField(panel, "weapon", Weapon.class);
            Player oldPlayer = new Player();
            panel.setPlayer(oldPlayer);
            oldWeapon.setTrigger(true);
            oldWeapon.getBullets().add(new Bullet(10, 10));

            state.addCrystalPoints();
            for (int i = 0; i < GameState.MAX_HEALTH / GameState.BULLET_DAMAGE; i++) {
                state.applyBulletHit();
            }
            progression.skipLevel();
            advanceTransition(progression);
            progression.skipLevel();
            advanceTransition(progression);

            panel.keyPressed(new KeyEvent(panel, KeyEvent.KEY_PRESSED,
                    System.currentTimeMillis(), 0, KeyEvent.VK_R, 'R'));
            timer.stop();

            Weapon restartedWeapon =
                    privateField(panel, "weapon", Weapon.class);
            Player restartedPlayer = privateField(panel, "player", Player.class);
            assertEquals(1, panel.getCurrentLevel());
            assertEquals(GameState.MAX_HEALTH, panel.getHealth());
            assertEquals(0, panel.getScore());
            assertFalse(panel.isGameOver());
            assertFalse(panel.isVictory());
            assertNotSame(oldWeapon, restartedWeapon);
            assertEquals(0, restartedWeapon.bulletCount());
            assertFalse(restartedWeapon.isTrigger());
            assertNotSame(oldPlayer, restartedPlayer);
        } finally {
            timer.stop();
        }
    }

    private static double distanceToPlayer(ChaseEnemy enemy,
            double playerX, double playerY) {
        double targetX = playerX + Player.getShipWidth() / 2.0;
        double targetY = playerY + Player.getShipHeight() / 2.0;
        double enemyX = enemy.getX() + ChaseEnemy.getShipWidth() / 2.0;
        double enemyY = enemy.getY() + ChaseEnemy.getShipHeight() / 2.0;
        return Math.hypot(targetX - enemyX, targetY - enemyY);
    }

    private static void advanceTransition(LevelProgression progression) {
        for (int i = 0; i < LevelProgression.TRANSITION_TICKS; i++) {
            progression.tickTransition();
        }
    }

    private static <T> T privateField(Object target, String name, Class<T> type)
            throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return type.cast(field.get(target));
    }
}
