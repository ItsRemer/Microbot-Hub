package net.runelite.client.plugins.microbot.slayer.combat;

import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.util.npc.Rs2NpcManager;
import net.runelite.client.plugins.microbot.util.npc.Rs2NpcStats;

/**
 * Tracks a monster attacking the player for prayer flicking purposes.
 */
public class SlayerMonster {
    // Default attack speed (4 ticks = 2.4 seconds) used when NPC data is unavailable
    private static final int DEFAULT_ATTACK_SPEED = 4;

    public Rs2NpcModel npc;
    public Rs2NpcStats rs2NpcStats;
    public AttackStyle attackStyle = AttackStyle.MELEE; // Default to melee
    public int lastAttack = 0;
    private boolean attackCycleSynchronized = false;
    private boolean attackObservedThisTick = false;
    private int attackObservedOnTick = -1;

    public SlayerMonster(Rs2NpcModel npc, Rs2NpcStats rs2NpcStats) {
        this.npc = npc;
        this.rs2NpcStats = rs2NpcStats;
        int attackSpeed = Rs2NpcManager.getAttackSpeed(npc.getId());
        // Use default if attack speed is invalid
        this.lastAttack = (attackSpeed > 0) ? attackSpeed : DEFAULT_ATTACK_SPEED;
    }

    /**
     * Gets the attack speed, using default if stats unavailable
     */
    public int getAttackSpeed() {
        if (rs2NpcStats != null && rs2NpcStats.getAttackSpeed() > 0) {
            return rs2NpcStats.getAttackSpeed();
        }
        return DEFAULT_ATTACK_SPEED;
    }

    /**
     * Records a real NPC attack event. The flicker consumes this on the next
     * GameTick so the full countdown starts after the observed attack tick.
     */
    public void markAttackObserved(int tick) {
        attackObservedThisTick = true;
        attackObservedOnTick = tick;
    }

    public boolean consumeAttackObservation(int currentTick) {
        if (!attackObservedThisTick) {
            return false;
        }

        attackObservedThisTick = false;
        attackCycleSynchronized = true;
        int elapsedTicks = attackObservedOnTick >= 0
                ? Math.max(0, currentTick - attackObservedOnTick)
                : 0;
        lastAttack = Math.max(
                0, getAttackSpeed() - elapsedTicks);
        attackObservedOnTick = -1;
        return true;
    }

    public boolean isAttackCycleSynchronized() {
        return attackCycleSynchronized;
    }

    /**
     * A missed hit or timing discrepancy means the next attack time is no
     * longer trustworthy. Protection stays on until a real attack event
     * establishes a fresh cycle.
     */
    public void markAttackCycleUncertain() {
        attackCycleSynchronized = false;
        attackObservedThisTick = false;
        attackObservedOnTick = -1;
    }
}
