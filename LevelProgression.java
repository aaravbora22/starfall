/**
 * Pure level-progression rules for the game.
 *
 * This class tracks the active level, the brief transition between levels, and
 * the temporary victory condition after the final level. It has no rendering
 * or Swing dependencies.
 *
 * @author Aarav Bora
 * @version December 10 2026
 */
public final class LevelProgression {

    public static final int MAX_LEVEL = 3;
    public static final int TRANSITION_TICKS = 30;

    public enum Completion {
        TRANSITION_STARTED,
        VICTORY,
        IGNORED
    }

    private int currentLevel = 1;
    private int transitionTicksRemaining;
    private boolean victory;

    /**
     * Completes the active level, starting a transition or marking the game
     * won when the final level is complete.
     *
     * @return the result of completing the level
     */
    public Completion completeLevel() {
        if (isTransitioning() || victory) {
            return Completion.IGNORED;
        }
        if (currentLevel == MAX_LEVEL) {
            victory = true;
            return Completion.VICTORY;
        }
        transitionTicksRemaining = TRANSITION_TICKS;
        return Completion.TRANSITION_STARTED;
    }

    /**
     * Starts the normal transition for Levels 1 and 2, but never skips the
     * final level.
     *
     * @return the result of requesting a level skip
     */
    public Completion skipLevel() {
        if (currentLevel == MAX_LEVEL) {
            return Completion.IGNORED;
        }
        return completeLevel();
    }

    /**
     * Advances the transition timer by one tick.
     *
     * @return true when the next level has become active
     */
    public boolean tickTransition() {
        if (!isTransitioning()) {
            return false;
        }
        transitionTicksRemaining--;
        if (transitionTicksRemaining == 0) {
            currentLevel++;
            return true;
        }
        return false;
    }

    /** Restores the game to Level 1. */
    public void reset() {
        currentLevel = 1;
        transitionTicksRemaining = 0;
        victory = false;
    }

    public int getCurrentLevel() {
        return currentLevel;
    }

    public int getNextLevel() {
        return Math.min(currentLevel + 1, MAX_LEVEL);
    }

    public int getTransitionTicksRemaining() {
        return transitionTicksRemaining;
    }

    public boolean isTransitioning() {
        return transitionTicksRemaining > 0;
    }

    public boolean isVictory() {
        return victory;
    }

    public int getPatrolEnemyCount() {
        return currentLevel == 3 ? 5 : 3;
    }

    public double getPatrolEnemySpeed() {
        switch (currentLevel) {
            case 1:
                return 1.3;
            case 2:
                return 1.55;
            default:
                return 1.75;
        }
    }

    public long getPatrolShootIntervalMillis() {
        switch (currentLevel) {
            case 1:
                return 1800;
            case 2:
                return 1400;
            default:
                return 1200;
        }
    }

    public int getInitialChaseEnemyCount() {
        if (currentLevel == 1) {
            return 0;
        }
        return currentLevel == 3 ? 3 : 2;
    }

    public int getChaseEnemyLimit() {
        return currentLevel == 3 ? 9 : 6;
    }

    public int getMaxChaseEnemiesOnScreen() {
        return currentLevel == 3 ? 3 : 2;
    }

    public double getChaseEnemySpeed() {
        return currentLevel == 3 ? 4.1 : 3.8;
    }

    public int getAsteroidCount() {
        if (currentLevel == 1) {
            return 1;
        }
        return currentLevel == 2 ? 3 : 4;
    }
}
