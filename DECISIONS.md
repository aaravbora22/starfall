# CS180 Project 5 - Starfall

Name: Aarav Bora

## Game Description

Starfall is a 2D space shooter game where the player controls a spaceship, shoots enemy ships, avoids asteroids and collects items. The game consists of 3 levels which progressively get harder, with the final level having a boss fight. The goal of the game is to survive all 3 levels and defeat the final boss without running out of health.

## Extra Feature

My extra feature is a boss fight in the final level where the boss has 3 different phases depending on its remaining health. In each phase, the boss changes its attack pattern, with the attacks getting more difficult and the boss summoning smaller enemies in its final phase.

## Why the Feature is the Right Size

This feature changes the gameplay as the player will have to change their strategy depending on which phase the boss is in. The phase transitions and the different attack patterns were implemented separately, and JUnit tests were used to verify the boss mechanics.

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

| Requirement | Where to see it |
|---|---|
| Title screen | Launch the game using `java Main.java`. Click Start Game or press Enter to start. |
| Player controls | Use WASD or the arrow keys to move and hold Space to shoot. |
| Two kinds of opponents | Patrolling enemies move horizontally and shoot bullets at the player. Chasing enemies follow the player's position. |
| Three kinds of things in the world | Asteroids block movement and bullets, health pickups restore health, and energy crystals increase the player's score. |
| Three stages | The game has 3 levels which progressively get harder. Press N to skip to the next level. |
| Animation | The player's spaceship has an animated engine flame and tilts when moving sideways. Patrolling enemies have animated engines and chasing enemies rotate towards the player. |
| Extra feature | The boss can be found in Level 3. It changes its attack pattern depending on its remaining health and summons chasing enemies in its final phase. |
| Status indicators | The player's health, score and current level are displayed on the HUD. The boss also has its own health bar and phase indicator. |
| Winning and losing | Defeating the final boss results in victory, while running out of health results in a Game Over screen. |
| Restarting | Press R or click the Restart button after winning or losing to start a fresh game. |

## Decision Log

### Entry 1 - Space Background and Player Spaceship (Step 1.1)

**Prompt(s):** I explained the overall idea of Starfall to the AI agent and asked it to remove the existing starter characters, create a space themed background and draw a spaceship using Graphics2D. I specifically asked it not to implement movement or any other gameplay mechanics yet.

**Result:** ACCEPTED. The starter display was replaced with a space background and the player's spaceship.

**Verified by:** Aarav Bora. I ran the game and visually checked that the spaceship and background were being displayed properly.

**Went wrong:** Scaffold flake. VS Code crashed while the agent was working on this task, so I was not sure if all the changes had been completed. Instead of asking it to implement everything again, I asked it to inspect the existing files and check which parts of the task were completed. I then ran the game and confirmed that the spaceship and background were working.

### Entry 2 - Player Movement and Screen Boundaries (Steps 1.2 and 1.3)

**Prompt(s):** I asked the agent to implement continuous movement using both WASD and the arrow keys. I also specified that the player should be able to move diagonally and stop moving when the keys are released. In a separate task, I asked it to implement screen boundaries.

**Result:** ACCEPTED. The player could move the spaceship around the screen, and the boundary logic prevented it from leaving the playing area.

**Verified by:** Aarav Bora. I ran the game and manually tested the movement and screen boundaries.

**Went wrong:** Nothing significant that I observed. I split movement and boundary collision into two separate tasks so that it would be easier to identify the cause of any issues instead of implementing both at once.

### Entry 3 - Chasing Enemies and Respawning (Step 3.1)

**Prompt(s):** I asked the agent to create a second type of enemy that continuously moves towards the player's current position. Unlike the patrolling enemies, these enemies would not shoot bullets and would instead damage the player by coming into contact with them.

**Result:** REJECTED the initial implementation because the chasing enemies did not respawn after being destroyed. I gave the agent a follow-up prompt specifying how the respawning mechanic should work. ACCEPTED the updated implementation after verifying that the enemies were respawning properly.

**Verified by:** Aarav Bora. I ran the game and tested the chasing enemies by moving around the screen and destroying them. I noticed that after both enemies were destroyed, no new chasing enemies appeared. After the changes were made, I ran the game again and verified that the enemies were respawning.

**Went wrong:** Specification gap. In my original prompt, I had specified that 2 chasing enemies should spawn, but I did not mention what should happen after they were destroyed. I asked the agent to implement a respawning mechanic with a 3 second delay, a maximum of 2 chasing enemies on the screen and a limit of 6 total enemies. This fixed the issue without having to rewrite the entire chasing enemy implementation.

### Entry 4 - Asteroids and Managing AI Tasks (Step 3.2)

**Prompt(s):** I asked the agent to create asteroids that act as stationary obstacles. The player should not be able to move through them, and bullets should disappear when they collide with an asteroid.

**Result:** ACCEPTED. Asteroids were added to the game and acted as obstacles for the player and bullets.

**Verified by:** Aarav Bora. I ran the game and manually checked that the asteroid mechanics were working.

**Went wrong:** Capability limit. As the project got bigger, the agent started taking a lot more time to understand the existing codebase before implementing a new feature. In some cases it spent around 15 minutes understanding the code. I realized that starting a new task for every small step was likely contributing to this issue. I started grouping related features in the same conversation and limited the scope of the prompts to the relevant files.

### Entry 5 - Collectible Items (Step 3.3)

**Prompt(s):** I asked the agent to implement health pickups that restore 20 health and energy crystals that increase the player's score by 50 points. I also specified spawn limits and that items should not spawn inside asteroids or on top of the player.

**Result:** ACCEPTED. The implementation separated the collectible items, spawning rules, collision detection and health and scoring effects into different classes and methods.

The `PickupSpawner` handles the timing and placement of items, while `GameState.applyHealthPickup` and `addCrystalPoints` handle their effects. The spawner also uses an injected `Random` object, allowing the spawning logic to be tested without opening the game window.

**Verified by:** Aarav Bora. I ran the game and checked that both types of collectibles could be collected and that their effects were applied.

**Went wrong:** No significant issues were observed during my verification. One important design decision was limiting the number of items and spawn attempts so that the game would not keep spawning unnecessary items or get stuck looking for a valid position.

### Entry 6 - Title Screen and HUD (Step 4.1)

**Prompt(s):** I asked the agent to implement a title screen with the game's name, goal, controls and a Start Game button. I also wanted to replace the existing health text with a health bar and display the score and current level.

**Result:** ACCEPTED. The title screen and HUD were implemented in `GamePanel`. A `started` boolean was used to prevent gameplay from updating before the player starts the game. The player could start by pressing Enter or clicking the Start Game button.

Space was not used as a start key because it was already being used for shooting. The HUD displayed the score, a health bar with the numerical health value and the current level.

**Verified by:** Aarav Bora. I launched the game and checked that the title screen and HUD worked properly before continuing to the next step.

**Went wrong:** Nothing significant that I observed. Keeping the presentation logic in `GamePanel` also helped preserve the separation between the game logic and the GUI.

### Entry 7 - Three-Phase Boss Fight (Steps 6.1 and 6.2)

**Prompt(s):** I split my extra feature into 2 separate tasks. In the first task, I asked the agent to implement the boss, its health, movement and phase transitions. In the second task, I asked it to implement the different attack patterns and enemy summoning mechanics for each phase.

**Result:** ACCEPTED. The final level contains a boss with 3 phases. In the first phase, the boss shoots towards the player. In the second phase, it fires bullets in a spread pattern. In the final phase, the boss attacks more frequently, moves faster and summons chasing enemies.

**Verified by:** Aarav Bora. I played the final level and checked that the boss fight and its different phases were working. I also verified that the game could be won by defeating the boss.

**Went wrong:** No significant issues were observed during my verification. Splitting the feature into 2 tasks made it easier to verify the health and phase transitions before introducing the more complicated attack patterns.

### Entry 8 - JUnit Testing (Step 8.1)

**Prompt(s):** I asked the agent to create meaningful JUnit tests for the existing game logic, including player movement, collisions, health, scoring, winning, losing, restarting and the boss mechanics. I specified that the tests should not require a GUI and that the existing gameplay logic should not be changed just to make the tests pass.

**Result:** ACCEPTED. JUnit tests were added to verify different parts of the game logic, including the extra feature.

**Verified by:** Aarav Bora. I compiled and ran the JUnit tests using the provided JUnit jar and confirmed that all the tests passed.

The commands used for testing were:

`javac -cp junit-platform-console-standalone-1.14.3.jar *.java`

`java -jar junit-platform-console-standalone-1.14.3.jar execute -cp . --scan-class-path`

**Went wrong:** No test failures were reported during my verification. Keeping the game logic separate from the rendering logic throughout development made it possible to test the game mechanics without having to open a Swing window.

## Asset Sources

- Player spaceship: Drawn programmatically using Java Graphics2D.
- Patrolling enemy spaceship: Drawn programmatically using Java Graphics2D.
- Chasing enemy spaceship: Drawn programmatically using Java Graphics2D.
- Boss spaceship: Drawn programmatically using Java Graphics2D.
- Asteroids: Drawn programmatically using Java Graphics2D.
- Health pickups and energy crystals: Drawn programmatically using Java Graphics2D.
- Space background, bullets, animations and particle effects: Drawn programmatically using Java Graphics2D.
- Original starter code and starter images: Provided by Purdue CS180.

## Verification

Manual gameplay verification and JUnit test execution were performed by Aarav Bora.
