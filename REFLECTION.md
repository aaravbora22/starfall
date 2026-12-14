# CS180 Project 5 - Reflection

Name: Aarav Bora

## Step 3.1 - Chasing Enemies and Respawning

One of the issues I ran into while developing Starfall was when I was implementing the second type of enemy, which was the chasing enemy. Unlike the patrolling enemies, I wanted these enemies to continuously move towards the player instead of moving horizontally and shooting bullets.

Part of my original prompt was:

> Spawn 2 chasing enemies along with the existing patrolling enemies.
>
> These enemies should continuously move towards the player's current position, even when the player changes direction.
>
> Make their movement speed slightly slower than the player's movement speed so that the player can escape them.

After the AI implemented this feature, I ran the game myself to verify if the enemies were working properly. The enemies were following the player and could be destroyed, but I noticed that once the chasing enemies were destroyed, they did not spawn again.

I would classify this issue as a specification gap because the AI technically did what I asked it to do. Looking back at my original prompt, I had only mentioned how many enemies should spawn and how they should behave, but I did not mention what should happen after they were destroyed.

Instead of asking the AI to redo the entire implementation, I gave it a more specific prompt which addressed the missing requirements.

Part of my follow-up prompt was:

> Respawn a chasing enemy 3 seconds after it is destroyed or collides with the player.
>
> Make sure there are no more than 2 chasing enemies on the screen at a time.
>
> Spawn new enemies near the top of the screen, away from the player.
>
> Limit the total number of chasing enemies to 6, including the initial 2 enemies, as we will implement level progression later.
>
> Make sure enemies do not respawn after the player loses.

The AI implemented a queue which keeps track of the enemies that are waiting to respawn. The following is an excerpt from the corrected implementation in `GamePanel.java`, retrieved from Git commit `b9cfb86`.

```java
private void scheduleChaseRespawn() {
    chaseRespawnQueue.add(CHASE_RESPAWN_TICKS);
}

private void processChaseRespawns() {
    for (int i = 0; i < chaseRespawnQueue.size(); i++) {
        chaseRespawnQueue.set(i, chaseRespawnQueue.get(i) - 1);
    }

    while (!chaseRespawnQueue.isEmpty()
            && chaseRespawnQueue.peekFirst() <= 0
            && chaseEnemies.size() < CHASE_MAX_ON_SCREEN
            && chaseTotalSpawned < CHASE_TOTAL_LIMIT) {
        chaseRespawnQueue.removeFirst();
        spawnSingleChase();
    }
}
```

The `scheduleChaseRespawn()` method adds a countdown of 47 ticks to the queue, which is approximately 3 seconds since each tick is 64 milliseconds. The `processChaseRespawns()` method decreases the countdown every tick and spawns another enemy once the countdown has ended, as long as the maximum number of enemies has not been reached. Having a total spawn limit was also important because otherwise the player would not be able to defeat all the enemies and progress to the next level.

After this change, I verified the feature by running the game again and continued with the next development step.

I do not have the original diff saved in Git as my first commit was made after this issue was fixed, but the code above shows how the respawning mechanic was implemented.

## What I Would Do Differently

One thing I learned from this experience is that even if the AI generates working code, it does not necessarily mean that the feature works the way I intended it to. A lot of it depends on how specific I am with my prompts.

If I were to do this project again, I would spend more time thinking about the different situations that could occur before giving the AI a prompt. I would also define what I want to verify before implementing a feature, as this would help me identify missing requirements earlier and reduce the number of follow-up prompts I need to send.
