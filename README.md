# Starfall

Starfall is a real-time 2D space shooter built with Java Swing and Graphics2D.

## Objective

Survive, collect energy crystals, and defeat the enemies in each level. Reach
Level 3 and defeat its boss to win. The game ends if the player's health reaches
zero.

## Controls

- **Enter** or click **Start Game** to begin.
- **W A S D** or the **arrow keys** to move.
- **Spacebar** to fire continuously while held.
- **N** to skip Levels 1 or 2. Press it again after each transition; it does not
  skip the Level 3 boss.
- **R** or click **Restart** on the victory or game-over screen to start again
  from Level 1.

## Levels

- **Level 1:** Patrol enemies and one asteroid; no chasing enemies.
- **Level 2:** Patrol and chasing enemies, with three asteroids and more frequent
  enemy fire.
- **Level 3:** The boss encounter, with four asteroids. The boss can summon
  chasing enemies in its final phase.

Levels 1 and 2 advance automatically after their enemies and respawns are
cleared. Health and score carry over between levels.

## Enemies and items

- **Patrol enemies** move horizontally and fire downward at the player.
- **Chasing enemies** home in on the player's position.
- **Asteroids** block the player's movement and absorb player and enemy bullets.
- **Health pickups** restore 20 health, up to the 100-point maximum.
- **Energy crystals** add 50 points to the score.

## Three-phase boss

The Level 3 boss starts with 300 health. Each player bullet deals 10 damage.

1. **Phase 1 — above 70% health:** Fires one aimed shot every 1.5 seconds.
2. **Phase 2 — above 30% through 70%:** Fires a five-bullet spread every second.
3. **Phase 3 — at or below 30%:** Moves faster, fires the spread every 0.75
   seconds, and summons chasing enemies every five seconds, up to two active
   summons.

Defeating the boss awards 1,000 points and wins the game.

## Compile and run

From the project directory:

```sh
javac *.java
java Main
```

Or launch the source file directly:

```sh
java Main.java
```

## Compile and run tests

The JUnit tests use the bundled standalone jar; no Maven or Gradle is required.

```sh
javac -cp junit-platform-console-standalone-1.14.3.jar *.java
java -jar junit-platform-console-standalone-1.14.3.jar execute -cp . --scan-class-path
```
