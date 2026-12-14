import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javax.swing.*;

/**
 * GamePanel class
 * A class that extends JPanel
 * Constructor sets background color, initializes the sprite array, generates
 * the starfield, and starts an animation timer
 *
 * @author Purdue CS
 * @version April 10, 2026
 */

class GamePanel extends JPanel implements KeyListener {
    // A list that contains the sprites to be animated
    private final ArrayList<Sprite> sprites;

    // The player spaceship, tracked separately so keyboard input can drive it
    private Player player;

    // The player's weapon, owning the bullets and the firing cooldown
    private final Weapon weapon;

    // The patrol enemies spawned near the top of the screen
    private final ArrayList<PatrolEnemy> enemies;

    // The chase enemies that continuously home in on the player
    private final ArrayList<ChaseEnemy> chaseEnemies;

    // The stationary asteroids that act as obstacles. The player cannot fly
    // through them and any bullet (player or enemy) is absorbed on contact.
    private final ArrayList<Asteroid> asteroids;

    // The collectible items currently on screen (health kits and crystals).
    // The spawn timing and placement rules live in the pure PickupSpawner; the
    // health/score effects live in GameState. This list only holds the items.
    private final ArrayList<Pickup> pickups;
    private final PickupSpawner pickupSpawner;

    // Respawn bookkeeping for chase enemies.
    private static final int CHASE_RESPAWN_TICKS = 47; // ~3 seconds at 64ms/tick
    private static final int CHASE_MAX_ON_SCREEN = 2;
    private static final int CHASE_TOTAL_LIMIT = 6;
    private int chaseTotalSpawned = 0;
    private final java.util.LinkedList<Integer> chaseRespawnQueue = new java.util.LinkedList<>();

    // The player's health, score and game-over condition. All the numeric
    // health/scoring rules live inside this pure, unit-testable object;
    // GamePanel only reports events to it (a bullet hit, an enemy destroyed)
    // and reads the values back for drawing. Keeping it separate means the
    // scoring logic can be tested with JUnit without any Swing/graphics setup.
    private final GameState gameState;

    // Counts animation ticks since the player died, so the Game Over banner can
    // be shown only briefly ("temporary") before the panel simply keeps the
    // frozen scene on screen. Restarting the game is a later step, so nothing
    // happens once the banner fades except that the screen stays still.
    private int gameOverTicks = 0;

    // How many ticks (~seconds at 64ms) the Game Over banner stays visible.
    private static final int GAME_OVER_BANNER_TICKS = 47;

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
        asteroids = new ArrayList<>();
        pickups = new ArrayList<>();
        pickupSpawner = new PickupSpawner();
        gameState = new GameState();
        setFocusable(true);
        addKeyListener(this);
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
        new Timer(64, e -> {
            // Once the player's health hits 0, gameplay is frozen: no movement,
            // no enemy updates, no collisions. We only keep advancing the banner
            // counter and repainting so the Game Over message can be shown for a
            // short time and the final scene stays on screen. Restarting is a
            // later step, so nothing else resumes after the banner fades.
            if (gameState.isGameOver()) {
                if (gameOverTicks < Integer.MAX_VALUE) {
                    gameOverTicks++;
                }
                repaint();
                return;
            }
            if (player != null) {
                player.update();
                // Advance the weapon: move existing bullets and, while the
                // spacebar is held and the cooldown has elapsed, spawn a new
                // one from the centre of the ship's nose.
                double muzzleX = player.getNoseCenterX() - Bullet.getWidth() / 2.0;
                double muzzleY = player.getNoseTopY();
                weapon.update(muzzleX, muzzleY);
            }
            // Spawn the patrol enemies once the frame width is known, then
            // advance each enemy (movement, bullets, and timed firing).
            if (enemies.isEmpty() && getWidth() > 0) {
                spawnEnemies();
            }
            // Spawn the asteroid obstacles once the frame width is known. They
            // are placed in the middle band of the screen so they never sit on
            // the player's start position (bottom centre) or the enemy spawn
            // points along the top.
            if (asteroids.isEmpty() && getWidth() > 0) {
                spawnAsteroids();
            }
            // Seed the first chase wave once the frame width is known.
            if (chaseTotalSpawned == 0 && getWidth() > 0) {
                spawnChaseEnemies();
            }
            // Process chase enemy respawns: decrement pending timers and bring
            // back one enemy at a time when its 3-second wait has elapsed, as
            // long as we are under both the on-screen cap and the total cap.
            processChaseRespawns();
            for (PatrolEnemy enemy : enemies) {
                enemy.update(getWidth(), getHeight());
            }
            // Advance each chase enemy toward the player's current position.
            if (player != null) {
                for (ChaseEnemy enemy : chaseEnemies) {
                    enemy.update(player.getX(), player.getY());
                }
            }
            // Resolve collisions after everything has moved for this frame so
            // the geometry being tested reflects the current tick.
            handleCollisions();
            // Try to place a new collectible on its own timer.
            trySpawnPickups();
            repaint();
        }).start();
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
        }

        if (player != null) {
            // 2. Enemy bullets vs player. Each bullet that connects costs the
            //    player one bullet-worth of health (and the bullet is consumed
            //    by the counter), so we apply the damage once per hit.
            int bulletHits = Collision.countEnemyBulletsVsPlayer(enemies, player);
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
            scheduleChaseRespawn();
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
                scheduleChaseRespawn();
            }
        }

        // 6. Bullets vs asteroids. Both player and enemy bullets are absorbed
        //    on contact with a rock, which is never destroyed. Detection lives
        //    in the pure Collision class; these calls only cull the bullets.
        Collision.resolvePlayerBulletsVsAsteroids(weapon, asteroids);
        Collision.resolveEnemyBulletsVsAsteroids(enemies, asteroids);

        if (player != null) {
            // 7. Pickups vs player. Each item the ship overlaps is collected:
            //    its effect is applied through GameState and the item is removed
            //    from both the pickup list and the render list.
            List<Pickup> collected =
                    Collision.findPickupsCollidingWithPlayer(pickups, player);
            for (Pickup p : collected) {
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

    // Spawns three enemy spaceships evenly spaced across the top of the screen.
    // Each gets a staggered firing phase so they do not all shoot in unison.
    // The enemies are also registered as sprites so the existing draw loop
    // renders their ships each frame.
    private void spawnEnemies() {
        int w = getWidth();
        int topY = 40;
        for (int i = 0; i < 3; i++) {
            double enemyX = w * (i + 1) / 4.0 - PatrolEnemy.getShipWidth() / 2.0;
            // Stagger the shots by a third of the interval per enemy.
            long offset = i * (PatrolEnemy.getShootIntervalMillis() / 3);
            PatrolEnemy enemy = new PatrolEnemy(enemyX, topY, offset);
            enemy.setAreaWidth(w);
            enemies.add(enemy);
            sprites.add(enemy);
        }
    }

    // Spawns three stationary asteroid obstacles spread across the middle band
    // of the screen. Their positions are chosen to clear the player's bottom
    // centre spawn and the enemies' top-edge spawn points, so nothing overlaps
    // on startup. They are registered as sprites so the existing draw loop
    // renders them each frame.
    private void spawnAsteroids() {
        int w = getWidth();
        int h = getHeight();
        // Relative positions in the open middle band, converted to pixels.
        double[][] rel = {{0.22, 0.40}, {0.66, 0.33}, {0.48, 0.62}};
        for (double[] r : rel) {
            Asteroid a = new Asteroid(r[0] * w - Asteroid.DEFAULT_SIZE / 2.0,
                    r[1] * h - Asteroid.DEFAULT_SIZE / 2.0);
            asteroids.add(a);
            sprites.add(a);
        }
    }

    // Spawns the two initial chasing enemies along with the patrol wave. They
    // are placed near the top, on the side of the screen farthest from the
    // player, and are registered as sprites so the draw loop renders them.
    private void spawnChaseEnemies() {
        spawnSingleChase();
        spawnSingleChase();
    }

    // Spawns exactly one chasing enemy near the top of the screen on the side
    // farthest from the player (so it does not appear on top of them), as long
    // as we are under both the on-screen cap and the total lifetime cap.
    private void spawnSingleChase() {
        int w = getWidth();
        if (w <= 0) {
            return;
        }
        if (chaseEnemies.size() >= CHASE_MAX_ON_SCREEN) {
            return;
        }
        if (chaseTotalSpawned >= CHASE_TOTAL_LIMIT) {
            return;
        }
        int topY = 80;
        double playerX = (player != null) ? player.getX() : w / 2.0;
        // Place the enemy on whichever half of the screen is farthest from the
        // player's current horizontal position.
        double center = (playerX < w / 2.0) ? w * 0.75 : w * 0.25;
        ChaseEnemy enemy = new ChaseEnemy(center - ChaseEnemy.getShipWidth() / 2.0, topY);
        chaseEnemies.add(enemy);
        sprites.add(enemy);
        chaseTotalSpawned++;
    }

    // Records that one chase enemy has just been removed and should return
    // after the respawn delay (queued as a countdown in ticks).
    private void scheduleChaseRespawn() {
        chaseRespawnQueue.add(CHASE_RESPAWN_TICKS);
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
                && chaseEnemies.size() < CHASE_MAX_ON_SCREEN
                && chaseTotalSpawned < CHASE_TOTAL_LIMIT) {
            chaseRespawnQueue.removeFirst();
            spawnSingleChase();
        }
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

        // Draw the heads-up display (health + score) and, if the player has
        // died, the temporary Game Over banner. These are pure rendering: they
        // only READ the values owned by GameState and never mutate game logic.
        drawHud(g2d);
        if (gameState.isGameOver() && gameOverTicks <= GAME_OVER_BANNER_TICKS) {
            drawGameOver(g2d);
        }
    }

    // Draws the current health and score in the top-left corner so the
    // mechanics can be verified while playing. This is read-only presentation;
    // the numbers themselves come from the testable GameState object.
    private void drawHud(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(new Font("Monospaced", Font.BOLD, 16));

        // Score, drawn in a calm cyan on the left.
        g.setColor(new Color(120, 220, 255));
        g.drawString("Score: " + gameState.getScore(), 12, 22);

        // Health, tinted from green to red as it drops, on the right side.
        int health = gameState.getHealth();
        int ratio = health * 255 / GameState.MAX_HEALTH;
        g.setColor(new Color(255 - ratio, ratio, 80));
        g.drawString("Health: " + health, 12, 44);
    }

    // Draws a centered, semi-transparent "Game Over" banner over the frozen
    // scene. It is only shown for a limited number of ticks (see the caller),
    // so it behaves as a temporary message. The final game-over screen and the
    // restart flow are intentionally left for later steps.
    private void drawGameOver(Graphics2D g) {
        int w = getWidth();
        int h = getHeight();

        // Fade the banner in/out over its display window.
        double progress = (double) gameOverTicks / GAME_OVER_BANNER_TICKS;
        double alpha = progress < 0.5 ? progress * 2.0 : (1.0 - progress) * 2.0;
        int a = (int) Math.round(Math.max(0.0, Math.min(1.0, alpha)) * 255);

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);

        // Dim the whole play area behind the text.
        g.setColor(new Color(0, 0, 0, Math.max(0, Math.min(160, a))));
        g.fillRect(0, 0, w, h);

        // "GAME OVER" heading, centered horizontally.
        g.setFont(new Font("SansSerif", Font.BOLD, 48));
        g.setColor(new Color(255, 90, 90, a));
        String over = "GAME OVER";
        int ow = g.getFontMetrics().stringWidth(over);
        g.drawString(over, (w - ow) / 2, h / 2 - 10);

        // Final score line under the heading.
        g.setFont(new Font("SansSerif", Font.PLAIN, 20));
        String finalScore = "Final Score: " + gameState.getScore();
        int fw = g.getFontMetrics().stringWidth(finalScore);
        g.setColor(new Color(220, 220, 255, a));
        g.drawString(finalScore, (w - fw) / 2, h / 2 + 24);
    }

    // --- Keyboard input: movement is continuous while a key is held down ---

    @Override
    public void keyPressed(KeyEvent e) {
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
        if (player == null) {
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

}
