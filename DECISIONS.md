# CS180 Project 5 - Starfall

Name: Aarav Bora

## Game Description

Starfall is a 2D space shooter game where the player controls a spaceship, shoots enemy ships, avoids asteroids and collects items. The game consists of 3 levels which progressively get harder, with the final level having a boss fight. The goal of the game is to survive all 3 levels and defeat the final boss without running out of health.

## Extra Feature

My extra feature is a boss fight in the final level where the boss has 3 different phases depending on its remaining health. In each phase, the boss changes its attack pattern, with the attacks getting more difficult and the boss summoning smaller enemies in its final phase.

## Why the Feature is the Right Size

This feature changes the gameplay as the player will have to change their strategy depending on which phase the boss is in. I will have to implement the phase transitions and the different attack patterns separately, and I plan to write at least 3 JUnit tests to verify the phase transitions, attack patterns and enemy summoning mechanics.

## Decomposition

| Step | Task | Oracle |
|---|---|---|
| 0 | Understand and run the starter code | Read + Run |
| 1.1 | Create the space background and player spaceship | Eyes + Run |
| 1.2 | Implement player movement using WASD and arrow keys | Test + Eyes |
| 1.3 | Implement screen boundaries to prevent the player from leaving the playing area | Test + Run |
| 2.1 | Create bullets and implement shooting mechanics | Test + Eyes |
| 2.2 | Create enemies that patrol and shoot at the player | Test + Eyes |
| 2.3 | Implement collision detection between bullets, enemies and the player | Test |
| 2.4 | Implement player health and scoring mechanics | Test + Run |
| 3.1 | Create a second type of enemy that chases the player | Test + Eyes |
| 3.2 | Implement asteroids that act as obstacles | Test + Run |
| 3.3 | Implement health pickups and energy crystals | Test + Run |
| 4.1 | Implement the title screen and display health, score and level during gameplay | Eyes |
| 4.2 | Implement winning, losing and restarting the game | Test + Run |
| 5.1 | Implement 3 different levels | Test + Run |
| 5.2 | Increase the difficulty between levels and implement a level skip key | Test + Run |
| 6.1 | Twist Part 1 - Implement the final boss, its health and phase transitions | Test |
| 6.2 | Twist Part 2 - Implement the different boss attack patterns and enemy summoning | Test + Eyes |
| 7.1 | Implement animations for the player and enemies | Eyes |
| 7.2 | Improve the visual appearance and balance the difficulty of the game | Eyes + Run |
| 8.1 | Complete and verify all JUnit tests, including tests for the extra feature | Test |
| 8.2 | Complete documentation and verify that the entire game runs correctly in Ed | Run + Review |

## Tour for the Grader

To be completed before the final submission.

## Decision Log

Entries will be added throughout the development of the game.

### Step 3.3 - Collectible items (health pickups and energy crystals)

- Split the work the same way as earlier features so it is JUnit-testable without any Graphics context: a new `Pickup` (position/type + `draw` only), a pure `PickupSpawner` (timing and placement rules), `Collision.findPickupsCollidingWithPlayer` (detection), and `GameState.applyHealthPickup` / `addCrystalPoints` (the health/score effects). `GamePanel` only glues these together each tick.
- Health kits restore `HEALTH_PICKUP_AMOUNT = 20`, clamped to `MAX_HEALTH = 100`; crystals add `CRYSTAL_POINTS = 50`. Effects are ignored once the game is over, matching the existing damage/scoring freeze.
- The spawner attempts one item every `SPAWN_INTERVAL_TICKS = 47` ticks (~3s) and enforces `MAX_PER_TYPE = 2` of each kind. If the first random type is at its cap it falls back to the other type so a full kind never blocks the other.
- To avoid spawning inside an asteroid or on top of the player, the spawner retries up to `MAX_SPAWN_ATTEMPTS` random positions and rejects any that overlap (using the same `Collision.overlaps` AABB test). If nothing is safe in a tick, no item spawns and the timer stays regular.
- Randomness is injected via a seeded `Random`, and the player's position and asteroid list are passed in as plain arguments, so a test can assert exact spawn positions/types without a running game.

### Step 4.1 - Title screen and HUD (health bar, score, level)

- The title screen and HUD are pure presentation + a one-way start latch, so they live entirely in `GamePanel` (no new pure logic classes): nothing here has numeric rules worth unit-testing, which keeps the existing `GameState`/`Collision`/`PickupSpawner` separation intact.
- A `started` boolean gates the whole game. Before it flips, the animation timer only advances the starfield twinkle and repaints, and `paintComponent` early-returns after drawing the title screen, so no sprites, bullets, spawns, collisions or HUD render until the player starts. Spawning still keys off `getWidth() > 0`, so the first tick after starting seeds enemies/asteroids/chase waves exactly as before.
- Two ways to start: pressing **Enter** (`keyPressed`) or clicking the **Start Game** button (`mousePressed` hit-tests the button `Rectangle`). Space was deliberately NOT added as a start key because it is the shoot key. The button rectangle is recomputed each title frame so the clickable area always matches what is drawn; `mouseMoved` toggles a hover highlight.
- The HUD is a thin translucent strip pinned to the top edge: score on the left, a bordered green-to-red health bar with the numeric `HP/100` value in the middle, and a static `LEVEL 1` on the right (progression is Step 5.1). The strip is short and semi-transparent so it stays readable over the starfield without covering the play area; all values are read-only from `GameState`.

## Asset Sources

To be updated as artwork and other assets are added to the game.
