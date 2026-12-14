import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import javax.swing.*;

/**
 * GamePanel class
 * A class that extends JPanel
 * Constructor sets background color, initializes the sprite array, generates
 * the starfield, and starts an animation timer
 *
 * @author Aarav Bora
 * @version December 10 2026
 */

class GamePanel extends JPanel implements KeyListener, MouseListener, MouseMotionListener {
    // A list that contains the sprites to be animated
    private final ArrayList<Sprite> sprites;

    // The player spaceship, tracked separately so keyboard input can drive it
    private Player player;

    // The player's weapon, owning the bullets and the firing cooldown
    private Weapon weapon;

    // The patrol enemies spawned near the top of the screen
    private final ArrayList<PatrolEnemy> enemies;

    // The chase enemies that continuously home in on the player
    private final ArrayList<ChaseEnemy> chaseEnemies;

    // The final-level boss, which replaces the regular enemy waves on Level 3.
    private Boss boss;
    private BossAttackController bossAttackController;
    private final ArrayList<EnemyBullet> bossBullets;

    // The stationary asteroids that act as obstacles. The player cannot fly
    // through them and any bullet (player or enemy) is absorbed on contact.
    private final ArrayList<Asteroid> asteroids;

    // The collectible items currently on screen (health kits and crystals).
    // The spawn timing and placement rules live in the pure PickupSpawner; the
    // health/score effects live in GameState. This list only holds the items.
    private final ArrayList<Pickup> pickups;
    private final ArrayList<VisualEffect> visualEffects;
    private PickupSpawner pickupSpawner;

    // Respawn bookkeeping for chase enemies.
    private static final int CHASE_RESPAWN_TICKS = 47; // ~3 seconds at 64ms/tick
    private int chaseTotalSpawned = 0;
    private final java.util.LinkedList<Integer> chaseRespawnQueue = new java.util.LinkedList<>();
    private boolean patrolWaveSpawned = false;

    // The player's health, score and game-over condition. All the numeric
    // health/scoring rules live inside this pure, unit-testable object;
    // GamePanel only reports events to it (a bullet hit, an enemy destroyed)
    // and reads the values back for drawing. Keeping it separate means the
    // scoring logic can be tested with JUnit without any Swing/graphics setup.
    private final GameState gameState;

    private final LevelProgression levelProgression = new LevelProgression();

    // Timer is stopped as soon as either terminal state is reached.
    private final Timer gameTimer;

    // Title-screen phase. Gameplay is suppressed until the player starts the
    // game, either by clicking the Start button or pressing Enter.
    private boolean started = false;

    // Bounds of the Start Game button, recomputed each frame the title screen
    // is drawn so the clickable rectangle always matches what is painted.
    private Rectangle startButton = new Rectangle();

    // Bounds of the Restart button on either terminal screen.
    private Rectangle restartButton = new Rectangle();

    // True while the mouse hovers the Start button, used to highlight it.
    private boolean startButtonHovered = false;
    private boolean restartButtonHovered = false;
    private boolean nPressed = false;

    // Positions and sizes of the stars in the background
    private final int[] starX;
    private final int[] starY;
    private final int[] starSize;

    // Twinkle tracker for the starfield
    private int twinkleStep = 0;

    private static final int NUM_STARS = 150;

    public GamePanel(Color color) {
        sprites = new ArrayList<>();
        weapon = new Weapon();
        enemies = new ArrayList<>();
        chaseEnemies = new ArrayList<>();
        bossBullets = new ArrayList<>();
        asteroids = new ArrayList<>();
        pickups = new ArrayList<>();
        visualEffects = new ArrayList<>();
        pickupSpawner = new PickupSpawner();
        gameState = new GameState();
        setFocusable(true);
        addKeyListener(this);
        addMouseListener(this);
        addMouseMotionListener(this);
        requestFocusInWindow();
        setBackground(color);

        // Generate random star positions for the space background
        Random rand = new Random(42);
        starX = new int[NUM_STARS];
        starY = new int[NUM_STARS];
        starSize = new int[NUM_STARS];
        for (int i = 0; i < NUM_STARS; i++) {
            starX[i] = rand.nextInt(800);
            starY[i] = rand.nextInt(600);
            starSize[i] = rand.nextInt(3) + 1;
        }

        // Sets a basic time that updates the player and repaints on a set interval
        gameTimer = new Timer(64, e -> updateGame());
        gameTimer.start();
    }

    private void updateGame() {
        if (!started) {
            // Title screen: keep the starfield twinkling by repainting, but do
            // not advance any gameplay logic until the player starts.
            repaint();
            return;
        }
        if (isGameFinished()) {
            gameTimer.stop();
            return;
        }
        if (levelProgression.isTransitioning()
                && !levelProgression.tickTransition()) {
            repaint();
            return;
        }
        if (player != null) {
            player.update();
            // Advance the weapon: move existing bullets and, while the
            // spacebar is held and the cooldown has elapsed, spawn a new one
            // from the centre of the ship's nose.
            double muzzleX = player.getNoseCenterX() - Bullet.getWidth() / 2.0;
            double muzzleY = player.getNoseTopY();
            weapon.update(muzzleX, muzzleY);
        }
        // Spawn asteroid obstacles once the frame width is known.
        if (asteroids.isEmpty() && getWidth() > 0) {
            spawnAsteroids();
        }
        if (levelProgression.getCurrentLevel() == LevelProgression.MAX_LEVEL) {
            if (boss == null && getWidth() > 0) {
                spawnBoss();
            }
        } else {
            // Spawn the patrol enemies once the frame width is known.
            if (!patrolWaveSpawned && getWidth() > 0) {
                spawnEnemies();
            }
            // Seed the chase wave for this level once the frame width is known.
            if (levelProgression.getInitialChaseEnemyCount() > 0
                    && chaseTotalSpawned == 0 && getWidth() > 0) {
                spawnChaseEnemies();
            }
        }
        // Process chase enemy respawns: decrement pending timers and bring back
        // enemies when their delay has elapsed, respecting both spawn caps.
        processChaseRespawns();
        for (PatrolEnemy enemy : enemies) {
            enemy.update(getWidth(), getHeight());
        }
        if (player != null) {
            for (ChaseEnemy enemy : chaseEnemies) {
                enemy.update(player.getX(), player.getY());
            }
        }
        if (boss != null) {
            boss.update(getWidth());
            advanceBossBullets();
            updateBossAttacks();
        }
        updateVisualEffects();
        handleCollisions();
        if (levelProgression.getCurrentLevel() == LevelProgression.MAX_LEVEL
                && boss != null && boss.isDefeated()) {
            completeCurrentLevel(false);
            repaint();
            return;
        }
        if (gameState.isGameOver()) {
            gameTimer.stop();
            repaint();
            return;
        }
        trySpawnPickups();
        if (areAllEnemiesDefeated()) {
            completeCurrentLevel(false);
        }
        repaint();
    }

    // Runs all collision checks for the current frame and applies their
    // immediate effects (removing bullets and destroyed enemies). Detection
    // itself lives in the pure, unit-testable Collision class; this method only
    // reacts to the results and keeps the game's own collections consistent.
    private void handleCollisions() {
        // 1. Player bullets vs enemy ships. The bullet is removed inside the
        //    collision logic; here we drop each destroyed enemy from the enemy
        //    and render lists AND award the kill points. A destroyed-by-gunfire
        //    enemy is the ONLY way to earn score.
        List<PatrolEnemy> destroyed =
                Collision.resolvePlayerBulletsVsEnemies(weapon, enemies);
        for (PatrolEnemy dead : destroyed) {
            enemies.remove(dead);
            sprites.remove(dead);
            gameState.addEnemyKill();
            spawnVisualEffect(dead.getX() + PatrolEnemy.getShipWidth() / 2.0,
                    dead.getY() + PatrolEnemy.getShipHeight() / 2.0,
                    VisualEffect.Type.ENEMY_DESTRUCTION);
        }

        if (boss != null && Collision.resolvePlayerBulletsVsBoss(weapon, boss)) {
            gameState.addBossKill();
        }

        if (player != null) {
            // 2. Enemy bullets vs player. Each bullet that connects costs the
            //    player one bullet-worth of health (and the bullet is consumed
            //    by the counter), so we apply the damage once per hit.
            int bulletHits = Collision.countEnemyBulletsVsPlayer(enemies, player);
            bulletHits += Collision.countBulletsVsPlayer(bossBullets, player);
            if (bulletHits > 0) {
                player.flashOnDamage();
            }
            for (int i = 0; i < bulletHits; i++) {
                gameState.applyBulletHit();
            }

            // 3. Enemy ship bodies vs the player (ramming). Each ramming enemy
            //    is removed WITHOUT awarding score, and costs the player the
            //    larger collision damage.
            List<PatrolEnemy> rammed =
                    Collision.findEnemyShipsCollidingWithPlayer(enemies, player);
            for (PatrolEnemy ram : rammed) {
                enemies.remove(ram);
                sprites.remove(ram);
                gameState.applyShipCollision();
                player.flashOnDamage();
                spawnVisualEffect(ram.getX() + PatrolEnemy.getShipWidth() / 2.0,
                        ram.getY() + PatrolEnemy.getShipHeight() / 2.0,
                        VisualEffect.Type.ENEMY_DESTRUCTION);
            }
        }

        // 4. Player bullets vs chase enemy ships. Each destroyed chase enemy is
        //    dropped from the chase and render lists and awards the larger
        //    chase-kill score.
        List<ChaseEnemy> chaseDestroyed =
                Collision.resolvePlayerBulletsVsChaseEnemies(weapon, chaseEnemies);
        for (ChaseEnemy dead : chaseDestroyed) {
            chaseEnemies.remove(dead);
            sprites.remove(dead);
            gameState.addChaseEnemyKill();
            spawnVisualEffect(dead.getX() + ChaseEnemy.getShipWidth() / 2.0,
                    dead.getY() + ChaseEnemy.getShipHeight() / 2.0,
                    VisualEffect.Type.ENEMY_DESTRUCTION);
            if (levelProgression.getCurrentLevel() != LevelProgression.MAX_LEVEL) {
                scheduleChaseRespawn();
            }
        }

        if (player != null) {
            // 5. Chase enemy bodies vs the player (ramming). Unlike a bullet,
            //    a chase enemy is removed WITHOUT awarding score and costs the
            //    player the collision damage.
            List<ChaseEnemy> chaseRammed =
                    Collision.findChaseShipsCollidingWithPlayer(chaseEnemies, player);
            for (ChaseEnemy ram : chaseRammed) {
                chaseEnemies.remove(ram);
                sprites.remove(ram);
                gameState.applyShipCollision();
                player.flashOnDamage();
                spawnVisualEffect(ram.getX() + ChaseEnemy.getShipWidth() / 2.0,
                        ram.getY() + ChaseEnemy.getShipHeight() / 2.0,
                        VisualEffect.Type.ENEMY_DESTRUCTION);
                if (levelProgression.getCurrentLevel() != LevelProgression.MAX_LEVEL) {
                    scheduleChaseRespawn();
                }
            }
        }

        // 6. Bullets vs asteroids. Both player and enemy bullets are absorbed
        //    on contact with a rock, which is never destroyed. Detection lives
        //    in the pure Collision class; these calls only cull the bullets.
        Collision.resolvePlayerBulletsVsAsteroids(weapon, asteroids);
        Collision.resolveEnemyBulletsVsAsteroids(enemies, asteroids);
        Collision.resolveBulletsVsAsteroids(bossBullets, asteroids);

        if (player != null) {
            // 7. Pickups vs player. Each item the ship overlaps is collected:
            //    its effect is applied through GameState and the item is removed
            //    from both the pickup list and the render list.
            List<Pickup> collected =
                    Collision.findPickupsCollidingWithPlayer(pickups, player);
            for (Pickup p : collected) {
                VisualEffect.Type effectType = p.getType() == Pickup.Type.HEALTH
                        ? VisualEffect.Type.HEALTH_PICKUP
                        : VisualEffect.Type.CRYSTAL_PICKUP;
                spawnVisualEffect(p.getX() + Pickup.getSize() / 2.0,
                        p.getY() + Pickup.getSize() / 2.0, effectType);
                if (p.getType() == Pickup.Type.HEALTH) {
                    gameState.applyHealthPickup();
                } else {
                    gameState.addCrystalPoints();
                }
                pickups.remove(p);
                sprites.remove(p);
            }
        }
    }

    private void updateVisualEffects() {
        Iterator<VisualEffect> iterator = visualEffects.iterator();
        while (iterator.hasNext()) {
            VisualEffect effect = iterator.next();
            effect.update();
            if (effect.isExpired()) {
                iterator.remove();
            }
        }
    }

    private void spawnVisualEffect(double x, double y, VisualEffect.Type type) {
        visualEffects.add(new VisualEffect(x, y, type));
    }

    // Advances the pickup spawn timer by one tick and, when an interval has
    // elapsed, asks the pure PickupSpawner to place a new item (respecting the
    // per-type cap and avoiding asteroids and the player). Any items returned
    // are added to both the pickup list and the render list.
    private void trySpawnPickups() {
        if (player == null || getWidth() <= 0) {
            return;
        }
        List<Pickup> spawned = pickupSpawner.step(
                getWidth(), getHeight(), asteroids,
                player.getX(), player.getY(),
                Player.getShipWidth(), Player.getShipHeight(),
                pickups);
        for (Pickup p : spawned) {
            pickups.add(p);
            sprites.add(p);
        }
    }

    // --- Game-state accessors (used by the renderer and, later, by tests) ---

    /**
     * @return the player's current health (0-100)
     */
    public int getHealth() {
        return gameState.getHealth();
    }

    /**
     * @return the player's current score
     */
    public int getScore() {
        return gameState.getScore();
    }

    /**
     * @return true once the player's health has reached 0 and the game is over
     */
    public boolean isGameOver() {
        return gameState.isGameOver();
    }

    /**
     * @return true once all enemies and their remaining respawns are defeated
     */
    public boolean isVictory() {
        return levelProgression.isVictory();
    }

    public int getCurrentLevel() {
        return levelProgression.getCurrentLevel();
    }

    private boolean isGameFinished() {
        return gameState.isGameOver() || levelProgression.isVictory();
    }

    private boolean areAllEnemiesDefeated() {
        if (levelProgression.getCurrentLevel() == LevelProgression.MAX_LEVEL) {
            return boss != null && boss.isDefeated();
        }
        if (!patrolWaveSpawned || !enemies.isEmpty()) {
            return false;
        }
        if (levelProgression.getInitialChaseEnemyCount() == 0) {
            return true;
        }
        return chaseEnemies.isEmpty()
                && chaseRespawnQueue.isEmpty()
                && chaseTotalSpawned >= levelProgression.getChaseEnemyLimit();
    }

    // Spawns this level's patrol enemies evenly across the top of the screen.
    // Each gets a staggered firing phase so they do not all shoot in unison.
    // The enemies are also registered as sprites so the existing draw loop
    // renders their ships each frame.
    private void spawnEnemies() {
        int w = getWidth();
        int topY = 40;
        int enemyCount = levelProgression.getPatrolEnemyCount();
        long shootInterval = levelProgression.getPatrolShootIntervalMillis();
        patrolWaveSpawned = true;
        for (int i = 0; i < enemyCount; i++) {
            double enemyX = w * (i + 1) / (enemyCount + 1.0)
                    - PatrolEnemy.getShipWidth() / 2.0;
            long offset = i * (shootInterval / enemyCount);
            PatrolEnemy enemy = new PatrolEnemy(enemyX, topY, offset,
                    levelProgression.getPatrolEnemySpeed(), shootInterval);
            enemy.setAreaWidth(w);
            enemies.add(enemy);
            sprites.add(enemy);
        }
    }

    // Spawns the level's stationary asteroid obstacles across the middle band
    // of the screen. Their positions clear the player's bottom-centre spawn
    // and enemy top-edge spawn points. They are registered as sprites so the
    // existing draw loop renders them each frame.
    private void spawnAsteroids() {
        int w = getWidth();
        int h = getHeight();
        // Relative positions in the open middle band, converted to pixels.
        double[][] positions;
        if (levelProgression.getCurrentLevel() == 1) {
            positions = new double[][] {{0.48, 0.42}};
        } else {
            positions = new double[][] {
                    {0.22, 0.40}, {0.66, 0.33}, {0.48, 0.62},
                    {0.48, 0.42}
            };
        }
        for (int i = 0; i < levelProgression.getAsteroidCount(); i++) {
            double[] r = positions[i];
            Asteroid a = new Asteroid(r[0] * w - Asteroid.DEFAULT_SIZE / 2.0,
                    r[1] * h - Asteroid.DEFAULT_SIZE / 2.0);
            asteroids.add(a);
            sprites.add(a);
        }
    }

    // Spawns the initial chasing enemies for this level along with its patrol
    // wave. They are placed near the top, away from the player, and registered
    // as sprites so the draw loop renders them.
    private void spawnChaseEnemies() {
        for (int i = 0; i < levelProgression.getInitialChaseEnemyCount(); i++) {
            spawnSingleChase();
        }
    }

    private void spawnBoss() {
        boss = new Boss((getWidth() - Boss.getBossWidth()) / 2.0, 90);
        bossAttackController = new BossAttackController();
        sprites.add(boss);
    }

    // Spawns exactly one chasing enemy near the top of the screen on the side
    // farthest from the player (so it does not appear on top of them), as long
    // as we are under both the on-screen cap and the total lifetime cap.
    private void spawnSingleChase() {
        int w = getWidth();
        if (w <= 0) {
            return;
        }
        if (chaseEnemies.size() >= levelProgression.getMaxChaseEnemiesOnScreen()) {
            return;
        }
        if (chaseTotalSpawned >= levelProgression.getChaseEnemyLimit()) {
            return;
        }
        ChaseEnemy enemy = createChaseEnemy(80);
        if (enemy == null) {
            return;
        }
        chaseEnemies.add(enemy);
        sprites.add(enemy);
        chaseTotalSpawned++;
    }

    private ChaseEnemy createChaseEnemy(int topY) {
        int w = getWidth();
        if (w <= 0) {
            return null;
        }
        double playerX = (player != null) ? player.getX() : w / 2.0;
        // Place the enemy on whichever half of the screen is farthest from the
        // player's current horizontal position.
        double center = (playerX < w / 2.0) ? w * 0.75 : w * 0.25;
        return new ChaseEnemy(
                center - ChaseEnemy.getShipWidth() / 2.0, topY,
                levelProgression.getChaseEnemySpeed());
    }

    private void spawnBossSummonedChaser() {
        if (chaseEnemies.size() >= BossAttackController.MAX_SUMMONED_ENEMIES) {
            return;
        }
        ChaseEnemy enemy = createChaseEnemy(220);
        if (enemy == null) {
            return;
        }
        chaseEnemies.add(enemy);
        sprites.add(enemy);
    }

    private void advanceBossBullets() {
        Iterator<EnemyBullet> iterator = bossBullets.iterator();
        while (iterator.hasNext()) {
            EnemyBullet bullet = iterator.next();
            bullet.step();
            if (bullet.isOffScreen(getWidth(), getHeight())) {
                iterator.remove();
            }
        }
    }

    private void updateBossAttacks() {
        if (bossAttackController == null || boss == null || player == null
                || boss.isDefeated()) {
            return;
        }
        BossAttackController.Update attack = bossAttackController.update(
                boss,
                player.getX() + Player.getShipWidth() / 2.0,
                player.getY() + Player.getShipHeight() / 2.0,
                chaseEnemies.size());
        bossBullets.addAll(attack.getBullets());
        if (attack.shouldSummonChaser()) {
            spawnBossSummonedChaser();
        }
    }

    // Records that one chase enemy has just been removed and should return
    // after the respawn delay (queued as a countdown in ticks).
    private void scheduleChaseRespawn() {
        if (chaseTotalSpawned + chaseRespawnQueue.size()
                < levelProgression.getChaseEnemyLimit()) {
            chaseRespawnQueue.add(CHASE_RESPAWN_TICKS);
        }
    }

    // Advances every pending respawn countdown by one tick and, whenever a
    // countdown has elapsed and the caps allow it, brings a new chase enemy
    // back onto the screen. This runs only while the player is alive (the
    // game-over freeze returns before this is reached), so no enemy respawns
    // after the player loses.
    private void processChaseRespawns() {
        // Tick down all pending timers once.
        for (int i = 0; i < chaseRespawnQueue.size(); i++) {
            chaseRespawnQueue.set(i, chaseRespawnQueue.get(i) - 1);
        }
        // Promote any that have finished waiting, one per frame, respecting
        // the on-screen and total caps.
        while (!chaseRespawnQueue.isEmpty()
                && chaseRespawnQueue.peekFirst() <= 0
                && chaseEnemies.size() < levelProgression.getMaxChaseEnemiesOnScreen()
                && chaseTotalSpawned < levelProgression.getChaseEnemyLimit()) {
            chaseRespawnQueue.removeFirst();
            spawnSingleChase();
        }
    }

    // Clears the completed level while preserving the player's health and
    // score. A fresh player, weapon and pickup timer start each new stage.
    private void clearLevelEntities() {
        sprites.clear();
        enemies.clear();
        chaseEnemies.clear();
        asteroids.clear();
        pickups.clear();
        visualEffects.clear();
        bossBullets.clear();
        chaseRespawnQueue.clear();
        chaseTotalSpawned = 0;
        patrolWaveSpawned = false;
        boss = null;
        bossAttackController = null;
        weapon = new Weapon();
        pickupSpawner = new PickupSpawner();
        player = new Player();
        setPlayer(player);
    }

    private void completeCurrentLevel(boolean skipRequested) {
        LevelProgression.Completion completion = skipRequested
                ? levelProgression.skipLevel()
                : levelProgression.completeLevel();
        if (completion == LevelProgression.Completion.IGNORED) {
            return;
        }
        clearLevelEntities();
        if (completion == LevelProgression.Completion.VICTORY) {
            gameTimer.stop();
        }
        repaint();
    }

    // Method to add sprites to the game panel
    public void addSprite(Sprite s) {
        this.sprites.add(s);
    }

    // Registers the player so keyboard input can control its movement
    public void setPlayer(Player p) {
        this.player = p;
        this.sprites.add(p);
        // Give the player the (shared) asteroid list so its movement logic can
        // treat them as solid obstacles. Because the list is held by reference,
        // asteroids added later (when the width becomes known) are respected.
        p.setObstacles(asteroids);
    }

    // Method that draws the starfield and then loops through all sprites
    // and draws them every time repaint is called by the timer
    protected void paintComponent(Graphics g) {
        // This super call is required!
        super.paintComponent(g);

        // Draw the twinkling starfield background
        for (int i = 0; i < NUM_STARS; i++) {
            int brightness = 150 + ((i * 13 + twinkleStep) % 106);
            g.setColor(new Color(brightness, brightness, 255));
            g.fillOval(starX[i], starY[i], starSize[i], starSize[i]);
        }
        twinkleStep = (twinkleStep + 1) % 106;

        // Until the player starts, paint only the animated starfield and the
        // title screen; no sprites, bullets or HUD are drawn yet.
        if (!started) {
            drawTitleScreen((Graphics2D) g);
            return;
        }

        if (isGameFinished()) {
            drawEndScreen((Graphics2D) g);
            return;
        }

        if (levelProgression.isTransitioning()) {
            drawHud((Graphics2D) g);
            drawLevelTransition((Graphics2D) g);
            return;
        }

        // Loop through sprites and call draw on each
        for (Sprite s : sprites) {
            s.draw((Graphics2D) g, s.getX(), s.getY(), getWidth(), getHeight());
        }

        // Draw the player's bullets on top of the sprites
        Graphics2D g2d = (Graphics2D) g;
        for (Bullet b : weapon.getBullets()) {
            b.draw(g2d);
        }

        // Draw the enemies' bullets on top as well, so they stay visible over
        // the ships. These render as red-orange plasma orbs, distinct from the
        // player's cyan laser bolts above.
        for (PatrolEnemy enemy : enemies) {
            for (EnemyBullet b : enemy.getBullets()) {
                b.draw(g2d);
            }
        }
        for (EnemyBullet bullet : bossBullets) {
            bullet.draw(g2d);
        }
        for (VisualEffect effect : visualEffects) {
            effect.draw(g2d);
        }

        // Draw the heads-up display. This is read-only presentation.
        drawHud(g2d);
        if (boss != null) {
            drawBossHealthBar(g2d);
        }
    }

    // Draws the heads-up display across a thin, semi-transparent strip pinned
    // to the very top of the screen: the current score on the left, a health
    // bar with its numerical value in the middle, and the level on the right.
    // The translucent background keeps the readouts legible over the starfield
    // without hiding gameplay, and the strip is short so the action below it
    // stays clear. This is read-only presentation; every number comes from the
    // testable GameState object.
    private void drawHud(Graphics2D g) {
        int w = getWidth();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        final int barH = 40;
        g.setColor(new Color(5, 1, 20, 170));
        g.fillRect(0, 0, w, barH);
        g.setColor(new Color(120, 220, 255, 160));
        g.fillRect(0, barH - 1, w, 1);

        int pad = Math.max(6, Math.min(12, w / 64));
        int baseline = 25;
        int fontSize = Math.max(10, Math.min(16, w / 50));
        String scoreText = "SCORE " + gameState.getScore();
        String levelText = "LEVEL " + levelProgression.getCurrentLevel();
        Font scoreFont = fittedFont(g, scoreText, "Monospaced", Font.BOLD,
                fontSize, 9, Math.max(1, w / 3));
        Font levelFont = fittedFont(g, levelText, "Monospaced", Font.BOLD,
                fontSize, 9, Math.max(1, w / 4));
        g.setFont(scoreFont);
        g.setColor(new Color(120, 220, 255));
        g.drawString(scoreText, pad, baseline);

        int health = gameState.getHealth();
        String healthText = health + "/" + GameState.MAX_HEALTH;
        Font healthFont = new Font("Monospaced", Font.BOLD,
                Math.max(9, Math.min(13, fontSize - 2)));
        int scoreRight = pad + g.getFontMetrics(scoreFont).stringWidth(scoreText);
        int levelWidth = g.getFontMetrics(levelFont).stringWidth(levelText);
        int levelX = w - pad - levelWidth;
        int healthStart = scoreRight + pad;
        int healthEnd = levelX - pad;
        int availableHealthWidth = Math.max(0, healthEnd - healthStart);

        g.setFont(healthFont);
        int labelWidth = g.getFontMetrics().stringWidth("HP");
        int valueWidth = g.getFontMetrics().stringWidth(healthText);
        int trackW = Math.min(150,
                Math.max(0, availableHealthWidth - labelWidth - valueWidth - 16));
        int trackH = 16;
        int trackY = (barH - trackH) / 2;

        if (trackW >= 36) {
            int groupWidth = labelWidth + 8 + trackW + 8 + valueWidth;
            int groupX = healthStart + (availableHealthWidth - groupWidth) / 2;
            g.setColor(new Color(200, 210, 240));
            g.drawString("HP", groupX, baseline);
            int barX = groupX + labelWidth + 8;
            g.setColor(new Color(40, 44, 66));
            g.fillRect(barX, trackY, trackW, trackH);
            g.setColor(new Color(120, 130, 170));
            g.drawRect(barX, trackY, trackW, trackH);

            double fraction = (double) health / GameState.MAX_HEALTH;
            int fillWidth = (int) Math.round(fraction * trackW);
            int ratio = (int) Math.round(fraction * 255);
            g.setColor(new Color(255 - ratio, ratio, 80));
            g.fillRect(barX, trackY, fillWidth, trackH);

            g.setColor(new Color(230, 235, 255));
            g.drawString(healthText, barX + trackW + 8, baseline);
        } else if (availableHealthWidth > 0) {
            String compactHealth = "HP " + healthText;
            Font compactFont = fittedFont(g, compactHealth, "Monospaced",
                    Font.BOLD, Math.max(9, fontSize - 2), 8,
                    availableHealthWidth);
            g.setFont(compactFont);
            g.setColor(new Color(230, 235, 255));
            g.drawString(compactHealth,
                    healthStart + (availableHealthWidth
                            - g.getFontMetrics().stringWidth(compactHealth)) / 2,
                    baseline);
        }

        g.setFont(levelFont);
        g.setColor(new Color(120, 220, 255));
        g.drawString(levelText, levelX, baseline);
    }

    private static Font fittedFont(Graphics2D g, String text, String family,
            int style, int maxSize, int minSize, int maxWidth) {
        for (int size = maxSize; size >= minSize; size--) {
            Font font = new Font(family, style, size);
            if (g.getFontMetrics(font).stringWidth(text) <= maxWidth) {
                return font;
            }
        }
        return new Font(family, style, minSize);
    }

    private static void drawGlassPanel(Graphics2D g, Rectangle bounds,
            Color accent) {
        if (bounds.width <= 0 || bounds.height <= 0) {
            return;
        }
        g.setColor(new Color(5, 1, 20, 225));
        g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 20, 20);
        g.setColor(new Color(accent.getRed(), accent.getGreen(),
                accent.getBlue(), 175));
        g.setStroke(new BasicStroke(1.5f));
        g.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 20, 20);
        if (bounds.height > 32) {
            g.setColor(new Color(accent.getRed(), accent.getGreen(),
                    accent.getBlue(), 190));
            g.fillRoundRect(bounds.x + 14, bounds.y + 16, 3,
                    bounds.height - 32, 3, 3);
        }
    }

    private void drawBossHealthBar(Graphics2D g) {
        int barWidth = Math.min(300, getWidth() - 24);
        if (barWidth <= 0) {
            return;
        }
        int x = (getWidth() - barWidth) / 2;
        int y = 52;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(new Font("Monospaced", Font.BOLD, 12));
        g.setColor(new Color(235, 210, 230));
        g.drawString("BOSS  PHASE " + (boss.getPhase().ordinal() + 1), x, y);

        int barY = y + 5;
        int barHeight = 12;
        g.setColor(new Color(45, 28, 48));
        g.fillRoundRect(x, barY, barWidth, barHeight, 8, 8);
        double healthRatio = (double) boss.getHealth() / Boss.MAX_HEALTH;
        int fillWidth = (int) Math.round(barWidth * healthRatio);
        g.setColor(new Color(235, 55, 110));
        g.fillRoundRect(x, barY, fillWidth, barHeight, 8, 8);
        g.setColor(new Color(255, 180, 210));
        g.drawRoundRect(x, barY, barWidth, barHeight, 8, 8);
    }

    // Draws the title screen shown before the player starts: the game name, a
    // short goal statement, the control scheme, and a Start Game button. It
    // reuses the twinkling starfield painted by the caller and keeps to the
    // same cyan/dark space palette. It also records the button's bounds (so a
    // click can hit-test it) and highlights it while hovered.
    private void drawTitleScreen(Graphics2D g) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        int cx = w / 2;
        int cy = h / 2;
        int panelWidth = Math.min(680, Math.max(0, w - 32));
        int panelHeight = Math.min(440, Math.max(0, h - 24));
        int panelX = cx - panelWidth / 2;
        int panelY = cy - panelHeight / 2;
        drawGlassPanel(g, new Rectangle(panelX, panelY, panelWidth, panelHeight),
                new Color(120, 220, 255));

        String title = "STARFALL";
        int titleY = Math.max(panelY + 70, cy - 150);
        g.setFont(fittedFont(g, title, "SansSerif", Font.BOLD, 64, 32,
                Math.max(1, panelWidth - 48)));
        int tw = g.getFontMetrics().stringWidth(title);
        g.setColor(new Color(120, 220, 255, 90));
        g.drawString(title, cx - tw / 2 - 2, titleY + 2);
        g.setColor(new Color(120, 220, 255, 60));
        g.drawString(title, cx - tw / 2 + 2, titleY - 2);
        g.setColor(new Color(190, 240, 255));
        g.drawString(title, cx - tw / 2, titleY);

        String[] goals = {
                "Survive the asteroid field and",
                "destroy the enemy fleet."
        };
        g.setFont(fittedFont(g, goals[0], "SansSerif", Font.PLAIN,
                18, 12, Math.max(1, panelWidth - 48)));
        g.setColor(new Color(220, 225, 250));
        for (int i = 0; i < goals.length; i++) {
            int goalWidth = g.getFontMetrics().stringWidth(goals[i]);
            g.drawString(goals[i], cx - goalWidth / 2, titleY + 44 + i * 21);
        }

        String[] lines = {
                "MOVE    W A S D  or  Arrow Keys",
                "SHOOT   Spacebar",
                "SKIP    N  (advance level)",
                "GOAL    Collect crystals and health",
                "        pickups. Stay alive."
        };
        g.setFont(fittedFont(g, lines[0], "Monospaced", Font.BOLD,
                16, 9, Math.max(1, panelWidth - 48)));
        int linesY = titleY + 108;
        for (int i = 0; i < lines.length; i++) {
            int lwLine = g.getFontMetrics().stringWidth(lines[i]);
            g.setColor(new Color(180, 190, 225));
            g.drawString(lines[i], cx - lwLine / 2, linesY + i * 22);
        }

        int btnW = Math.min(220, Math.max(0, panelWidth - 48));
        int btnH = 48;
        int buttonY = Math.min(cy + 100, panelY + panelHeight - 88);
        buttonY = Math.max(buttonY, linesY + (lines.length - 1) * 22 + 18);
        startButton = new Rectangle(cx - btnW / 2, buttonY, btnW, btnH);

        drawActionButton(g, startButton, "START GAME", startButtonHovered);

        String hint = "or press ENTER";
        g.setFont(fittedFont(g, hint, "SansSerif", Font.PLAIN, 14, 10,
                Math.max(1, panelWidth - 48)));
        int hw = g.getFontMetrics().stringWidth(hint);
        g.setColor(new Color(150, 160, 200));
        g.drawString(hint, cx - hw / 2, startButton.y + btnH + 22);
    }

    private static void drawActionButton(Graphics2D g, Rectangle bounds,
            String label, boolean hovered) {
        Color face = hovered
                ? new Color(120, 220, 255, 70) : new Color(20, 28, 60, 200);
        Color edge = hovered
                ? new Color(200, 245, 255) : new Color(120, 220, 255);
        g.setColor(face);
        g.fillRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 14, 14);
        g.setColor(edge);
        g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(bounds.x, bounds.y, bounds.width, bounds.height, 14, 14);

        g.setFont(fittedFont(g, label, "SansSerif", Font.BOLD, 22, 12,
                Math.max(1, bounds.width - 24)));
        int textWidth = g.getFontMetrics().stringWidth(label);
        g.setColor(edge);
        g.drawString(label, bounds.x + (bounds.width - textWidth) / 2,
                bounds.y + (bounds.height + g.getFontMetrics().getAscent()) / 2 - 2);
    }

    // Leaves the title screen and begins gameplay. Called when the player
    // clicks the Start button or presses Enter. Enemy/asteroid/pickup spawning
    // happens on the next timer tick now that the started flag is set.
    private void startGame() {
        started = true;
        startButtonHovered = false;
        restartButtonHovered = false;
        requestFocusInWindow();
        repaint();
    }

    // Resets all run-specific state while keeping the panel and starfield.
    private void restartGame() {
        sprites.clear();
        enemies.clear();
        chaseEnemies.clear();
        asteroids.clear();
        pickups.clear();
        visualEffects.clear();
        bossBullets.clear();
        chaseRespawnQueue.clear();
        chaseTotalSpawned = 0;
        patrolWaveSpawned = false;
        boss = null;
        bossAttackController = null;
        levelProgression.reset();
        gameState.reset();
        weapon = new Weapon();
        pickupSpawner = new PickupSpawner();
        player = null;
        setPlayer(new Player());
        started = true;
        startButtonHovered = false;
        restartButtonHovered = false;
        requestFocusInWindow();
        gameTimer.start();
        repaint();
    }

    // Draws a title-screen-style result page over the starfield.
    private void drawEndScreen(Graphics2D g) {
        int w = getWidth();
        int h = getHeight();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        int cx = w / 2;
        int cy = h / 2;
        int panelWidth = Math.min(500, Math.max(0, w - 32));
        int panelHeight = Math.min(300, Math.max(0, h - 24));
        int panelX = cx - panelWidth / 2;
        int panelY = cy - panelHeight / 2;
        boolean victory = levelProgression.isVictory();
        Color accent = victory
                ? new Color(120, 220, 255) : new Color(255, 110, 120);
        drawGlassPanel(g,
                new Rectangle(panelX, panelY, panelWidth, panelHeight), accent);

        String title = levelProgression.isVictory() ? "VICTORY!" : "GAME OVER";
        g.setFont(fittedFont(g, title, "SansSerif", Font.BOLD, 56, 32,
                Math.max(1, panelWidth - 48)));
        int titleWidth = g.getFontMetrics().stringWidth(title);
        g.setColor(victory ? new Color(190, 240, 255)
                : new Color(255, 140, 150));
        g.drawString(title, cx - titleWidth / 2, panelY + 88);

        String finalScore = "Final Score: " + gameState.getScore();
        g.setFont(fittedFont(g, finalScore, "SansSerif", Font.PLAIN, 22, 14,
                Math.max(1, panelWidth - 48)));
        int scoreWidth = g.getFontMetrics().stringWidth(finalScore);
        g.setColor(new Color(220, 225, 250));
        g.drawString(finalScore, cx - scoreWidth / 2, panelY + 132);

        int buttonWidth = Math.min(220, Math.max(0, panelWidth - 48));
        restartButton = new Rectangle(cx - buttonWidth / 2, panelY + 166,
                buttonWidth, 48);
        drawActionButton(g, restartButton, "RESTART", restartButtonHovered);

        String hint = "or press R";
        g.setFont(fittedFont(g, hint, "SansSerif", Font.PLAIN, 14, 10,
                Math.max(1, panelWidth - 48)));
        int hintWidth = g.getFontMetrics().stringWidth(hint);
        g.setColor(new Color(150, 160, 200));
        g.drawString(hint, cx - hintWidth / 2,
                restartButton.y + restartButton.height + 22);
    }

    private void drawLevelTransition(Graphics2D g) {
        int cx = getWidth() / 2;
        int cy = getHeight() / 2;
        int boxWidth = Math.max(0, Math.min(440, getWidth() - 40));
        int boxX = cx - boxWidth / 2;
        int boxY = cy - 55;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        drawGlassPanel(g, new Rectangle(boxX, boxY, boxWidth, 110),
                new Color(120, 220, 255));

        String title = "LEVEL " + levelProgression.getNextLevel();
        g.setFont(fittedFont(g, title, "SansSerif", Font.BOLD, 30, 20,
                Math.max(1, boxWidth - 48)));
        int titleWidth = g.getFontMetrics().stringWidth(title);
        g.setColor(new Color(190, 240, 255));
        g.drawString(title, cx - titleWidth / 2, cy - 8);

        g.setFont(new Font("SansSerif", Font.PLAIN, 16));
        String message = "INCOMING";
        int messageWidth = g.getFontMetrics().stringWidth(message);
        g.setColor(new Color(200, 210, 240));
        g.drawString(message, cx - messageWidth / 2, cy + 24);
    }

    // --- Keyboard input: movement is continuous while a key is held down ---

    @Override
    public void keyPressed(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_N) {
            if (!nPressed) {
                nPressed = true;
                if (started && !isGameFinished()
                        && !levelProgression.isTransitioning()) {
                    completeCurrentLevel(true);
                }
            }
            return;
        }
        if (isGameFinished()) {
            if (e.getKeyCode() == KeyEvent.VK_R) {
                restartGame();
            }
            return;
        }
        // While on the title screen, Enter (or Return) starts the game and no
        // other key is processed. This keeps input from reaching the player
        // before gameplay begins.
        if (!started) {
            if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                startGame();
            }
            return;
        }
        if (levelProgression.isTransitioning()) {
            return;
        }
        if (player == null) {
            return;
        }
        switch (e.getKeyCode()) {
            case KeyEvent.VK_W:
            case KeyEvent.VK_UP:
                player.setUp(true);
                break;
            case KeyEvent.VK_S:
            case KeyEvent.VK_DOWN:
                player.setDown(true);
                break;
            case KeyEvent.VK_A:
            case KeyEvent.VK_LEFT:
                player.setLeft(true);
                break;
            case KeyEvent.VK_D:
            case KeyEvent.VK_RIGHT:
                player.setRight(true);
                break;
            case KeyEvent.VK_SPACE:
                weapon.setTrigger(true);
                break;
            default:
                break;
        }
    }

    @Override
    public void keyReleased(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_N) {
            nPressed = false;
        }
        if (!started || isGameFinished()
                || levelProgression.isTransitioning() || player == null) {
            return;
        }
        switch (e.getKeyCode()) {
            case KeyEvent.VK_W:
            case KeyEvent.VK_UP:
                player.setUp(false);
                break;
            case KeyEvent.VK_S:
            case KeyEvent.VK_DOWN:
                player.setDown(false);
                break;
            case KeyEvent.VK_A:
            case KeyEvent.VK_LEFT:
                player.setLeft(false);
                break;
            case KeyEvent.VK_D:
            case KeyEvent.VK_RIGHT:
                player.setRight(false);
                break;
            case KeyEvent.VK_SPACE:
                weapon.setTrigger(false);
                break;
            default:
                break;
        }
    }

    @Override
    public void keyTyped(KeyEvent e) {
        // Not used for movement
    }

    // --- Mouse input: handles the title-screen Start and result-screen Restart buttons ---

    @Override
    public void mousePressed(MouseEvent e) {
        if (isGameFinished() && restartButton.contains(e.getPoint())) {
            restartGame();
            return;
        }
        // On the title screen, a click inside the Start button begins gameplay.
        if (!started && startButton.contains(e.getPoint())) {
            startGame();
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        if (isGameFinished()) {
            boolean over = restartButton.contains(e.getPoint());
            if (over != restartButtonHovered) {
                restartButtonHovered = over;
                repaint();
            }
            return;
        }
        // Highlight the Start button while the cursor is over it.
        if (!started) {
            boolean over = startButton.contains(e.getPoint());
            if (over != startButtonHovered) {
                startButtonHovered = over;
                repaint();
            }
        }
    }

    @Override
    public void mouseClicked(MouseEvent e) {
        // Handled in mousePressed.
    }

    @Override
    public void mouseDragged(MouseEvent e) {
        // Not used.
    }

    @Override
    public void mouseEntered(MouseEvent e) {
        // Not used.
    }

    @Override
    public void mouseExited(MouseEvent e) {
        // Clear the hover highlight when the cursor leaves the panel.
        if (!started && startButtonHovered) {
            startButtonHovered = false;
            repaint();
        }
        if (restartButtonHovered) {
            restartButtonHovered = false;
            repaint();
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        // Not used.
    }

}
