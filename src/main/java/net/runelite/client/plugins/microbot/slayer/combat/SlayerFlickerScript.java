package net.runelite.client.plugins.microbot.slayer.combat;

import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Actor;
import net.runelite.api.NPC;
import net.runelite.api.Projectile;
import net.runelite.api.events.NpcDespawned;
import net.runelite.client.plugins.microbot.Microbot;
import net.runelite.client.plugins.microbot.api.npc.models.Rs2NpcModel;
import net.runelite.client.plugins.microbot.slayer.PrayerFlickStyle;
import net.runelite.client.plugins.microbot.slayer.SlayerConfig;
import net.runelite.client.plugins.microbot.slayer.SlayerPrayer;
import net.runelite.client.plugins.microbot.util.math.Rs2Random;
import net.runelite.client.plugins.microbot.util.npc.Rs2NpcManager;
import net.runelite.client.plugins.microbot.util.player.Rs2Player;
import net.runelite.client.plugins.microbot.util.prayer.Rs2Prayer;
import net.runelite.client.plugins.microbot.util.prayer.Rs2PrayerEnum;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

/**
 * Handles prayer flicking for slayer combat.
 * Based on AIOFighter's FlickerScript.
 */
@Slf4j
public class SlayerFlickerScript {

    // Default attack speed (4 ticks = 2.4 seconds) used when NPC stats are unavailable
    private static final int DEFAULT_ATTACK_SPEED = 4;
    private static final int PRE_ARM_TIMEOUT_TICKS = 16;

    public static final AtomicReference<List<SlayerMonster>> currentMonstersAttackingUsRef = new AtomicReference<>(new ArrayList<>());
    private final AtomicReference<List<Rs2NpcModel>> npcsRef = new AtomicReference<>(new ArrayList<>());

    private SlayerConfig config;
    private SlayerPrayer activePrayer = null;
    private int tickToFlick = 0;
    private int preArmedNpcIndex = -1;
    private int preArmExpiresAtTick = -1;
    private Rs2PrayerEnum preArmedPrayer = null;
    private boolean isRunning = false;

    public void start(SlayerConfig config) {
        this.config = config;
        this.isRunning = true;
        log.info("SlayerFlickerScript started");
    }

    public void stop() {
        this.isRunning = false;
        currentMonstersAttackingUsRef.set(new ArrayList<>());
        activePrayer = null;
        log.info("SlayerFlickerScript stopped");
    }

    /**
     * Sets the active prayer for flicking
     */
    public void setActivePrayer(SlayerPrayer prayer) {
        if (this.activePrayer != prayer) {
            this.activePrayer = prayer;
            log.info("FlickerScript: Active prayer set to {}", prayer != null ? prayer.getDisplayName() : "null");
        }
    }

    /**
     * Clears active prayer (for task reset)
     */
    public void clearActiveProfile() {
        this.activePrayer = null;
    }

    public void resetCombatTracking() {
        currentMonstersAttackingUsRef.set(new ArrayList<>());
        npcsRef.set(new ArrayList<>());
        activePrayer = null;
        tickToFlick = 0;
        preArmedNpcIndex = -1;
        preArmExpiresAtTick = -1;
        preArmedPrayer = null;
    }

    /**
     * Stops all protection-prayer activity before looting, banking, or
     * teleporting. Unlike resetCombatTracking(), this also turns off an
     * overhead that was activated by fallback NPC-style detection when no
     * task profile exists.
     */
    public void suspendForNonCombat() {
        resetCombatTracking();
        disableProtectionPrayers();
    }

    public boolean isRunning() {
        return isRunning;
    }

    /**
     * Called every game tick from the plugin
     */
    public void onGameTick() {
        if (!isRunning || config == null) {
            return;
        }

        PrayerFlickStyle style = config.prayerFlickStyle();
        if (style != PrayerFlickStyle.LAZY_FLICK &&
            style != PrayerFlickStyle.PERFECT_LAZY_FLICK &&
            style != PrayerFlickStyle.MIXED_LAZY_FLICK &&
            style != PrayerFlickStyle.PERFECT_FLICK) {
            return;
        }

        // Update NPC snapshot
        npcsRef.set(Microbot.getRs2NpcCache().query()
                .where(npc -> npc.getInteracting() == Microbot.getClient().getLocalPlayer())
                .toList());

        // Remove monsters that no longer exist
        currentMonstersAttackingUsRef.updateAndGet(monsters -> {
            List<SlayerMonster> updated = new ArrayList<>(monsters);
            updated.removeIf(monster ->
                    npcsRef.get().stream().noneMatch(npc -> npc.getIndex() == monster.npc.getIndex())
            );
            return updated;
        });

        // GameTick is delivered after the client has processed the current
        // server tick. A prayer click sent from this callback therefore
        // protects the following server tick, so submit it one countdown
        // step before the conceptual hit window.
        switch (style) {
            case LAZY_FLICK:
                tickToFlick = 2;
                break;
            case PERFECT_LAZY_FLICK:
                tickToFlick = 1;
                break;
            case MIXED_LAZY_FLICK:
                tickToFlick = Rs2Random.betweenInclusive(1, 2);
                break;
            default:
                break;
        }

        // Refresh tracked attackers even when the list starts empty. Previously
        // this was called from inside the loop below, so the first attacker was
        // not registered until a hitsplat forced a reset.
        resetLastAttack(false);

        if (style == PrayerFlickStyle.PERFECT_FLICK) {
            handlePerfectFlick();
            return;
        }

        handleLazyFlickThreatWindow();
    }

    /**
     * Combines every attacker's independent attack timer into one protection
     * decision for this tick. This is important in multi-combat: a hitsplat
     * from one NPC must not switch prayer off while another NPC is due to
     * attack.
     */
    private void handleLazyFlickThreatWindow() {
        List<SlayerMonster> dueAttackers = new ArrayList<>();
        int currentTick = Microbot.getClient().getTickCount();

        for (SlayerMonster monster :
                currentMonstersAttackingUsRef.get()) {
            if (monster.npc.isDead()) {
                continue;
            }

            // The attack has already been processed with the prayer state
            // that was active at the start of this tick. Begin a fresh,
            // full-speed countdown after the observed attack.
            if (monster.consumeAttackObservation(currentTick)) {
                if (monster.lastAttack <= tickToFlick) {
                    dueAttackers.add(monster);
                }
                continue;
            }

            // Engagement time is not attack time: melee NPCs may spend
            // several ticks walking into range. Stay protected until a real
            // melee hitsplat or ranged/magic projectile launch synchronizes
            // the cycle.
            if (!monster.isAttackCycleSynchronized()) {
                dueAttackers.add(monster);
                continue;
            }

            monster.lastAttack--;

            // Do not assume a delayed NPC attacked merely because its nominal
            // timer reached zero. Prayer remains active until the real attack
            // is observed, covering movement, pathing, and server delay.
            if (monster.lastAttack <= tickToFlick) {
                dueAttackers.add(monster);
            }
        }

        Rs2PrayerEnum prayer =
                selectProtectionPrayer(dueAttackers);
        if (prayer != null) {
            if (!Rs2Prayer.isPrayerActive(prayer)) {
                Rs2Prayer.toggle(prayer, true);
                log.debug("Lazy-flicking {} for {} due attacker(s)",
                        prayer, dueAttackers.size());
            }
        } else if (!hasPendingPreArm()) {
            disableProtectionPrayers();
        }
    }

    /**
     * Selects one overhead for the current tick. A configured task prayer
     * wins; otherwise the most common due attack style wins. If styles are
     * tied, retaining the already-active overhead avoids a needless swap.
     */
    private Rs2PrayerEnum selectProtectionPrayer(
            List<SlayerMonster> dueAttackers) {
        if (dueAttackers.isEmpty()) {
            return null;
        }

        if (activePrayer != null
                && activePrayer != SlayerPrayer.NONE) {
            return activePrayer.getPrayer();
        }

        int melee = 0;
        int magic = 0;
        int ranged = 0;
        for (SlayerMonster monster : dueAttackers) {
            Rs2PrayerEnum prayer = getPrayerToActivate(monster);
            if (prayer == Rs2PrayerEnum.PROTECT_MAGIC) {
                magic++;
            } else if (prayer == Rs2PrayerEnum.PROTECT_RANGE) {
                ranged++;
            } else if (prayer == Rs2PrayerEnum.PROTECT_MELEE) {
                melee++;
            }
        }

        int maximum = Math.max(melee, Math.max(magic, ranged));
        if (maximum <= 0) {
            return null;
        }
        if (melee == maximum
                && Rs2Prayer.isPrayerActive(
                    Rs2PrayerEnum.PROTECT_MELEE)) {
            return Rs2PrayerEnum.PROTECT_MELEE;
        }
        if (magic == maximum
                && Rs2Prayer.isPrayerActive(
                    Rs2PrayerEnum.PROTECT_MAGIC)) {
            return Rs2PrayerEnum.PROTECT_MAGIC;
        }
        if (ranged == maximum
                && Rs2Prayer.isPrayerActive(
                    Rs2PrayerEnum.PROTECT_RANGE)) {
            return Rs2PrayerEnum.PROTECT_RANGE;
        }
        if (magic == maximum) {
            return Rs2PrayerEnum.PROTECT_MAGIC;
        }
        if (ranged == maximum) {
            return Rs2PrayerEnum.PROTECT_RANGE;
        }
        return Rs2PrayerEnum.PROTECT_MELEE;
    }

    /**
     * Performs a classic 1-tick flick: while combat is active the selected
     * protection prayer is toggled off and immediately back on every game tick.
     * If combat begins with prayer off, the first pulse simply enables it.
     */
    private void handlePerfectFlick() {
        boolean inCombat = Rs2Player.isInteracting()
                || !currentMonstersAttackingUsRef.get().isEmpty()
                || hasPendingPreArm();
        if (!inCombat) {
            disableProtectionPrayersOutOfCombat();
            return;
        }

        Rs2PrayerEnum prayer = getPerfectFlickPrayer();
        if (prayer == null) {
            return;
        }

        if (Rs2Prayer.isPrayerActive(prayer)) {
            Rs2Prayer.toggle(prayer);
            Rs2Prayer.toggle(prayer);
            log.debug("Perfect-flicked {}", prayer);
        } else {
            Rs2Prayer.toggle(prayer);
            log.debug("Enabled {} for perfect flicking", prayer);
        }
    }

    private Rs2PrayerEnum getPerfectFlickPrayer() {
        if (activePrayer != null && activePrayer != SlayerPrayer.NONE) {
            return activePrayer.getPrayer();
        }
        if (hasPendingPreArm() && preArmedPrayer != null) {
            return preArmedPrayer;
        }

        for (SlayerMonster monster :
                currentMonstersAttackingUsRef.get()) {
            if (!monster.npc.isDead()) {
                return getPrayerToActivate(monster);
            }
        }
        return Rs2PrayerEnum.PROTECT_MELEE;
    }

    /**
     * Arms protection before the script clicks Attack. Waiting until an NPC
     * visibly attacks can already be too late for that server tick.
     */
    public void prepareForIncomingAttack(Rs2NpcModel npc) {
        if (!usesTimedProtectionPrayer() || npc == null || npc.isDead()) {
            return;
        }

        Rs2PrayerEnum prayer = getPrayerForNpc(npc);
        if (prayer != null && !Rs2Prayer.isPrayerActive(prayer)) {
            Rs2Prayer.toggle(prayer, true);
            log.debug("Pre-armed {} before attacking {}",
                    prayer, npc.getName());
        }
        preArmedNpcIndex = npc.getIndex();
        preArmedPrayer = prayer;
        preArmExpiresAtTick =
                Microbot.getClient().getTickCount()
                        + PRE_ARM_TIMEOUT_TICKS;
    }

    /**
     * Ranged and magic protection is normally resolved when the projectile is
     * launched, not when it later reaches the player. Use that launch to
     * synchronize the next predicted attack.
     */
    public void onProjectileMoved(Projectile projectile) {
        if (!usesLazyFlick() || projectile == null) {
            return;
        }

        Actor source = projectile.getSourceActor();
        Actor target = projectile.getTargetActor();
        if (!(source instanceof NPC)
                || target != Microbot.getClient().getLocalPlayer()) {
            return;
        }

        int sourceIndex = ((NPC) source).getIndex();
        int currentTick = Microbot.getClient().getTickCount();
        currentMonstersAttackingUsRef.get().stream()
                .filter(monster ->
                        monster.npc.getIndex() == sourceIndex)
                .filter(monster ->
                        monster.attackStyle != AttackStyle.MELEE)
                .findFirst()
                .ifPresent(monster ->
                        monster.markAttackObserved(currentTick));
    }

    private void disableProtectionPrayersOutOfCombat() {
        if (currentMonstersAttackingUsRef.get().isEmpty()
                && !Rs2Player.isInteracting()
                && (Rs2Prayer.isPrayerActive(
                        Rs2PrayerEnum.PROTECT_MELEE)
                    || Rs2Prayer.isPrayerActive(
                        Rs2PrayerEnum.PROTECT_MAGIC)
                    || Rs2Prayer.isPrayerActive(
                        Rs2PrayerEnum.PROTECT_RANGE)
                    || Rs2Prayer.isQuickPrayerEnabled())) {
            Rs2Prayer.disableAllPrayers();
        }
    }

    private void disableProtectionPrayers() {
        if (Rs2Prayer.isPrayerActive(
                Rs2PrayerEnum.PROTECT_MELEE)) {
            Rs2Prayer.toggle(
                    Rs2PrayerEnum.PROTECT_MELEE, false);
        }
        if (Rs2Prayer.isPrayerActive(
                Rs2PrayerEnum.PROTECT_MAGIC)) {
            Rs2Prayer.toggle(
                    Rs2PrayerEnum.PROTECT_MAGIC, false);
        }
        if (Rs2Prayer.isPrayerActive(
                Rs2PrayerEnum.PROTECT_RANGE)) {
            Rs2Prayer.toggle(
                    Rs2PrayerEnum.PROTECT_RANGE, false);
        }
    }

    /**
     * Gets the appropriate prayer to activate for a specific monster.
     * Uses the profile prayer if set, otherwise determines from the monster's attack style.
     */
    private Rs2PrayerEnum getPrayerToActivate(SlayerMonster monster) {
        if (activePrayer != null && activePrayer != SlayerPrayer.NONE) {
            return activePrayer.getPrayer();
        }

        if (monster.attackStyle != null) {
            switch (monster.attackStyle) {
                case MAGE: return Rs2PrayerEnum.PROTECT_MAGIC;
                case RANGED: return Rs2PrayerEnum.PROTECT_RANGE;
                default: return Rs2PrayerEnum.PROTECT_MELEE;
            }
        }
        return Rs2PrayerEnum.PROTECT_MELEE;
    }

    /**
     * Called when an NPC despawns
     */
    public void onNpcDespawned(NpcDespawned npcDespawned) {
        if (!isRunning) return;

        int idx = npcDespawned.getNpc().getIndex();
        currentMonstersAttackingUsRef.updateAndGet(monsters ->
                monsters.stream()
                        .filter(m -> m.npc.getIndex() != idx)
                        .collect(Collectors.toList())
        );
    }

    /**
     * Called when a hitsplat is applied to the local player.
     */
    public void onPlayerHit() {
        if (!usesLazyFlick()) return;

        // A local-player hitsplat is a reliable completion signal for ordinary
        // melee attacks. Projectile attacks are synchronized at launch because
        // their impact can occur several ticks later.
        List<SlayerMonster> meleeAttackers =
                currentMonstersAttackingUsRef.get().stream()
                        .filter(monster ->
                                !monster.npc.isDead())
                        .filter(monster ->
                                monster.attackStyle
                                    == AttackStyle.MELEE)
                        .collect(Collectors.toList());

        List<SlayerMonster> animatingAttackers =
                meleeAttackers.stream()
                        .filter(monster ->
                                monster.npc.getAnimation() != -1)
                        .collect(Collectors.toList());

        // A hitsplat event has no source actor. In multi-combat, only assign it
        // when one animating melee NPC is unambiguous; otherwise keep every
        // uncertain cycle protected instead of risking a false resync.
        List<SlayerMonster> observedAttackers;
        if (meleeAttackers.size() == 1) {
            observedAttackers = meleeAttackers;
        } else if (animatingAttackers.size() == 1) {
            observedAttackers = animatingAttackers;
        } else {
            observedAttackers = new ArrayList<>();
        }
        int currentTick = Microbot.getClient().getTickCount();
        observedAttackers.forEach(monster ->
                monster.markAttackObserved(currentTick));
    }

    public void resetLastAttack(boolean forceReset) {
        List<Rs2NpcModel> npcs = npcsRef.get();
        currentMonstersAttackingUsRef.updateAndGet(monsters -> {
            List<SlayerMonster> updated = new ArrayList<>(monsters);
            for (Rs2NpcModel npc : npcs) {
                if (npc.getIndex() == preArmedNpcIndex) {
                    preArmedNpcIndex = -1;
                    preArmExpiresAtTick = -1;
                    preArmedPrayer = null;
                }

                SlayerMonster m = updated.stream()
                        .filter(x -> x.npc.getIndex() == npc.getIndex())
                        .findFirst()
                        .orElse(null);

                String style = Rs2NpcManager.getAttackStyle(npc.getId());
                // Default to MELEE if no attack style data available
                AttackStyle attackStyle = (style != null) ? mapToAttackStyle(style) : AttackStyle.MELEE;

                if (m != null) {
                    m.attackStyle = attackStyle;
                    if (forceReset) {
                        m.markAttackCycleUncertain();
                    }
                } else if (!npc.isDead()) {
                    var stats = Rs2NpcManager.getStats(npc.getId());
                    // Create monster even without stats, using defaults
                    SlayerMonster toAdd = new SlayerMonster(npc, stats);
                    toAdd.attackStyle = attackStyle;
                    updated.add(toAdd);
                    log.debug("Added monster to tracking: {} (stats: {}, style: {})",
                            npc.getName(), stats != null ? "available" : "using defaults", attackStyle);
                }
            }
            return updated;
        });
    }

    private boolean hasPendingPreArm() {
        if (preArmedNpcIndex < 0 || preArmExpiresAtTick < 0) {
            return false;
        }

        if (Microbot.getClient().getTickCount()
                <= preArmExpiresAtTick) {
            return true;
        }

        preArmedNpcIndex = -1;
        preArmExpiresAtTick = -1;
        preArmedPrayer = null;
        return false;
    }

    private boolean usesTimedProtectionPrayer() {
        if (!isRunning || config == null) {
            return false;
        }

        PrayerFlickStyle style = config.prayerFlickStyle();
        return style == PrayerFlickStyle.LAZY_FLICK
                || style == PrayerFlickStyle.PERFECT_LAZY_FLICK
                || style == PrayerFlickStyle.MIXED_LAZY_FLICK
                || style == PrayerFlickStyle.PERFECT_FLICK;
    }

    private boolean usesLazyFlick() {
        if (!isRunning || config == null) {
            return false;
        }

        PrayerFlickStyle style = config.prayerFlickStyle();
        return style == PrayerFlickStyle.LAZY_FLICK
                || style == PrayerFlickStyle.PERFECT_LAZY_FLICK
                || style == PrayerFlickStyle.MIXED_LAZY_FLICK;
    }

    private Rs2PrayerEnum getPrayerForNpc(Rs2NpcModel npc) {
        if (activePrayer != null && activePrayer != SlayerPrayer.NONE) {
            return activePrayer.getPrayer();
        }

        String style = Rs2NpcManager.getAttackStyle(npc.getId());
        AttackStyle attackStyle = style != null
                ? mapToAttackStyle(style) : AttackStyle.MELEE;
        switch (attackStyle) {
            case MAGE:
                return Rs2PrayerEnum.PROTECT_MAGIC;
            case RANGED:
                return Rs2PrayerEnum.PROTECT_RANGE;
            default:
                return Rs2PrayerEnum.PROTECT_MELEE;
        }
    }

    /**
     * Maps a string attack style to AttackStyle enum
     */
    private AttackStyle mapToAttackStyle(String style) {
        if (style == null || style.isEmpty()) {
            return AttackStyle.MELEE;
        }

        String lowerCaseStyle = style.toLowerCase();

        if (lowerCaseStyle.contains(",")) {
            String[] styles = lowerCaseStyle.split(",");
            lowerCaseStyle = styles[0].trim();
        }

        if (lowerCaseStyle.contains("melee") || lowerCaseStyle.contains("crush") ||
                lowerCaseStyle.contains("slash") || lowerCaseStyle.contains("stab")) {
            return AttackStyle.MELEE;
        } else if (lowerCaseStyle.contains("magic")) {
            return AttackStyle.MAGE;
        } else if (lowerCaseStyle.contains("ranged")) {
            return AttackStyle.RANGED;
        } else {
            return AttackStyle.MELEE;
        }
    }
}
