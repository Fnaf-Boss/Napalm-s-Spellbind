package com.npcspellbind;

import com.npcspellbind.network.NpcBeamPacket;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ICastData;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import io.redspace.ironsspellbooks.spells.CastingMobAimingData;
import io.redspace.ironsspellbooks.spells.ender.TeleportSpell;
import io.redspace.ironsspellbooks.spells.fire.BurningDashSpell;

import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

public class NpcCasterTick {

    private static final int OFFENSE = SpellSlotType.OFFENSE.ordinal();
    private static final int DEFENSE = SpellSlotType.DEFENSE.ordinal();
    private static final int ESCAPE = SpellSlotType.ESCAPE.ordinal();
    private static final int SUPPORT = SpellSlotType.SUPPORT.ordinal();
    private static final int SUMMON = SpellSlotType.SUMMON.ordinal();

    private static final SpellSlotType[] SLOT_TYPES = SpellSlotType.values();
    private static final int[] CAST_ORDER = {ESCAPE, DEFENSE, OFFENSE, SUPPORT, SUMMON};

    private static class CasterState {
        final MagicData magic = new MagicData(true);
        final int[] cooldowns = new int[NpcSpellStore.SLOT_COUNT];

        AbstractSpell spell;
        CastType castType;
        int spellLevel;
        int spellSlot = -1;
        int channelTicks;

        int targetEntityId = -1;
        int cachedTargetId = -1;
        int cacheUntilTick;

        double targetX;
        double targetY;
        double targetZ;

        boolean wasShiftKeyDown;

        List<Predicate<LivingEntity>> cachedRules;
        NonNullList<ItemStack> cachedScrolls;

        List<Entity> summonsToReplace = List.of();

        CasterState(LivingEntity npc) {
            magic.setSyncedData(new SyncedSpellData(npc));
        }
    }

    private final Map<UUID, CasterState> states = new HashMap<>();
    private final Map<ServerLevel, Long> summonScanTimes = new HashMap<>();
    private final Map<ServerLevel, Set<UUID>> summonersWithLivingSummons = new HashMap<>();

    @SubscribeEvent
    public void onEntityLeave(EntityLeaveLevelEvent event) {
        Entity entity = event.getEntity();
        CasterState state = states.remove(entity.getUUID());

        if (state != null && entity instanceof LivingEntity npc && state.spell != null) {
            cancelCast(npc, state);
        }
    }

    @SubscribeEvent
    public void onServerStopped(ServerStoppedEvent event) {
        states.clear();
        summonScanTimes.clear();
        summonersWithLivingSummons.clear();
    }

    @SubscribeEvent
    public void onLivingDamage(LivingDamageEvent.Post event) {
        LivingEntity npc = event.getEntity();

        if (npc.level().isClientSide
                || !NpcSpellStore.isEasyNPC(npc)
                || !NpcSpellBehavior.cancelsCastingOnDamage(npc)) {
            return;
        }

        CasterState state = states.get(npc.getUUID());

        if (state != null && state.spell != null) {
            cancelCast(npc, state, true);
        }
    }

    @SubscribeEvent
    public void onLivingTick(EntityTickEvent.Post event) {
        Entity entity = event.getEntity();

        if (!(entity instanceof LivingEntity npc)
                || npc.level().isClientSide
                || !NpcSpellStore.isEasyNPC(npc)) {
            return;
        }

        if (!npc.isAlive()) {
            removeCaster(npc);
            return;
        }

        SpellSlotType.tick();

        try {
            tickNpc(npc);
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.error(
                    "NPC spell tick failed for {}",
                    npc.getUUID(),
                    exception
            );

            CasterState state = states.get(npc.getUUID());

            if (state != null && state.spell != null) {
                cancelCast(npc, state);
            }
        }
    }

    private void removeCaster(LivingEntity npc) {
        CasterState state = states.remove(npc.getUUID());

        if (state != null && state.spell != null) {
            cancelCast(npc, state);
        }
    }

    private void tickNpc(LivingEntity npc) {
        CasterState state = states.computeIfAbsent(
                npc.getUUID(),
                ignored -> new CasterState(npc)
        );

        if (state.spell != null) {
            progressChannel(npc, state);
            return;
        }

        for (int i = 0; i < state.cooldowns.length; i++) {
            if (state.cooldowns[i] > 0) {
                state.cooldowns[i]--;
            }
        }

        if (state.cachedScrolls != null
                && state.cachedRules != null
                && !state.cachedRules.isEmpty()
                && state.cachedTargetId >= 0) {

            LivingEntity target = targetById(npc, state.cachedTargetId);
            double range = NpcSpellStore.getRange(npc);

            boolean targetStillValid = target != null
                    && npc.distanceToSqr(target) <= range * range
                    && NpcTargetRules.isValidTarget(npc, target, state.cachedRules)
                    && npc.hasLineOfSight(target);

            if (targetStillValid) {
                LivingEntity threat = threatOf(npc, state.cachedRules);

                if (trySlots(npc, state, state.cachedScrolls, target, threat)) {
                    return;
                }
            } else {
                state.cachedTargetId = -1;
                state.cacheUntilTick = 0;
            }
        }

        if (npc.tickCount % 20 != 0) {
            return;
        }

        NonNullList<ItemStack> scrolls = NpcSpellStore.readScrolls(npc);
        state.cachedScrolls = scrolls;

        if (!hasUsableScroll(scrolls)) {
            state.cachedRules = List.of();
            state.cachedTargetId = -1;
            return;
        }

        List<Predicate<LivingEntity>> rules =
                NpcTargetRules.allowedTargetPredicates(npc);

        state.cachedRules = rules;

        if (rules.isEmpty()) {
            state.cachedTargetId = -1;
            return;
        }

        LivingEntity target = pickTarget(npc, state, rules);
        LivingEntity threat = threatOf(npc, rules);

        trySlots(npc, state, scrolls, target, threat);
    }

    private boolean trySlots(
            LivingEntity npc,
            CasterState state,
            NonNullList<ItemStack> scrolls,
            LivingEntity target,
            LivingEntity threat
    ) {
        for (int slot : CAST_ORDER) {
            if (trySlot(npc, state, scrolls, slot, target, threat)) {
                return true;
            }
        }

        return false;
    }

    private boolean trySlot(
            LivingEntity npc,
            CasterState state,
            NonNullList<ItemStack> scrolls,
            int slot,
            LivingEntity target,
            LivingEntity threat
    ) {
        if (slot < 0
                || slot >= SLOT_TYPES.length
                || slot >= state.cooldowns.length
                || slot >= scrolls.size()
                || state.cooldowns[slot] > 0) {
            return false;
        }

        ItemStack scroll = scrolls.get(slot);

        if (scroll.isEmpty()
                || !NpcSpellStore.isScroll(scroll)
                || SpellSlotType.ofScroll(scroll) != SLOT_TYPES[slot]
                || SpellSlotType.isManualOnly(scroll)) {
            return false;
        }

        SpellData data = SpellSlotType.spellOf(scroll);

        if (data == null || data.getSpell() == null) {
            return false;
        }

        AbstractSpell spell = data.getSpell();

        boolean resetSummons = slot == SUMMON
                && NpcSpellBehavior.resetsSummonsOnRecast(npc);

        boolean hasOwnedSummons = false;

        if (slot == SUMMON
                && (!NpcSpellConfig.ALLOW_SUMMON_RECASTING.get() || resetSummons)) {

            hasOwnedSummons = hasLivingSummons(npc);

            if (!NpcSpellConfig.ALLOW_SUMMON_RECASTING.get() && hasOwnedSummons) {
                return false;
            }
        }

        LivingEntity castTarget = target;
        boolean shouldCast;

        if (slot == OFFENSE) {
            shouldCast = target != null;
        } else if (slot == DEFENSE) {
            shouldCast = npc.getHealth() < npc.getMaxHealth() * 0.7f || threat != null;
            castTarget = null;
        } else if (slot == ESCAPE) {
            shouldCast = threat != null
                    && (threat.distanceToSqr(npc) < 36.0 || wasRecentlyHurt(npc));

            castTarget = threat;
        } else if (slot == SUPPORT) {
            shouldCast = npc.getHealth() < npc.getMaxHealth() * 0.9f || target != null;
            castTarget = null;
        } else if (slot == SUMMON) {
            shouldCast = target != null;
            castTarget = null;
        } else {
            return false;
        }

        if (!shouldCast) {
            return false;
        }

        int spellLevel;

        try {
            spellLevel = spell.getLevelFor(data.getLevel(), npc);
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.error(
                    "Could not calculate the level of spell {} for NPC {}",
                    spell.getSpellId(),
                    npc.getUUID(),
                    exception
            );

            state.cooldowns[slot] = 40;
            return false;
        }

        return startCast(npc, state, slot, spell, spellLevel, castTarget, threat);
    }

    private boolean startCast(
            LivingEntity npc,
            CasterState state,
            int slot,
            AbstractSpell spell,
            int spellLevel,
            LivingEntity target,
            LivingEntity threat
    ) {
        Level level = npc.level();

        try {
            if (!spell.checkPreCastConditions(level, spellLevel, npc, state.magic)) {
                state.cooldowns[slot] = 20;
                return false;
            }
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.error(
                    "Pre-cast check failed for {} on NPC {}",
                    spell.getSpellId(),
                    npc.getUUID(),
                    exception
            );

            state.cooldowns[slot] = 40;
            return false;
        }

        int castTime;
        CastType castType;

        try {
            castTime = spell.getEffectiveCastTime(spellLevel, npc);
            castType = spell.getCastType();
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.error(
                    "Could not prepare spell {} for NPC {}",
                    spell.getSpellId(),
                    npc.getUUID(),
                    exception
            );

            state.cooldowns[slot] = 40;
            return false;
        }

        List<Entity> previousSummons = slot == SUMMON
                && NpcSpellBehavior.resetsSummonsOnRecast(npc)
                ? getOwnedSummons(npc)
                : List.of();

        try {
            state.magic.initiateCast(
                    spell,
                    spellLevel,
                    Math.max(castTime, 1),
                    CastSource.MOB,
                    "mainhand"
            );

            applyMobCastData(npc, state, spell, target);
            spell.onServerPreCast(level, spellLevel, npc, state.magic);
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.error(
                    "Could not start spell {} for NPC {}",
                    spell.getSpellId(),
                    npc.getUUID(),
                    exception
            );

            if (state.magic.isCasting()) {
                completeSpell(npc, state, spell, spellLevel, true);
            } else {
                state.magic.resetCastingState();
            }

            state.cooldowns[slot] = 40;
            return false;
        }

        if (slot == ESCAPE && threat != null) {
            faceAway(npc, threat);
        } else if (target != null) {
            faceTarget(npc, target);
        }

        npc.swing(InteractionHand.MAIN_HAND, true);

        if (castTime <= 0 || castType == CastType.INSTANT) {
            boolean castSucceeded = true;

            try {
                spell.onCast(level, spellLevel, npc, CastSource.MOB, state.magic);
            } catch (RuntimeException exception) {
                NpcSpellbind.LOGGER.error(
                        "Instant spell {} failed for NPC {}",
                        spell.getSpellId(),
                        npc.getUUID(),
                        exception
                );

                castSucceeded = false;
            }

            boolean completed = completeSpell(
                    npc,
                    state,
                    spell,
                    spellLevel,
                    !castSucceeded
            );

            if (slot == SUMMON && castSucceeded && completed) {
                removePreviousSummons(npc, previousSummons);
            }

            state.cooldowns[slot] = castSucceeded && completed
                    ? cooldownFor(npc, spell)
                    : 40;

            return true;
        }

        state.spell = spell;
        state.castType = castType;
        state.spellLevel = spellLevel;
        state.spellSlot = slot;
        state.channelTicks = 0;
        state.targetEntityId = target == null ? -1 : target.getId();
        state.wasShiftKeyDown = npc.isShiftKeyDown();
        state.summonsToReplace = previousSummons;

        if (target != null) {
            state.targetX = target.getX();
            state.targetY = target.getEyeY();
            state.targetZ = target.getZ();
        } else {
            state.targetX = 0;
            state.targetY = 0;
            state.targetZ = 0;
        }

        npc.setShiftKeyDown(true);

        if (spell == SpellRegistry.RAY_OF_SIPHONING_SPELL.get()) {
            sendBeamState(npc, castTime, state.targetX, state.targetY, state.targetZ, true);
        }

        return true;
    }

    private void progressChannel(LivingEntity npc, CasterState state) {
        AbstractSpell spell = state.spell;

        if (spell == null) {
            return;
        }

        if (!state.magic.isCasting()) {
            clearCastState(npc, state);
            return;
        }

        if (NpcSpellBehavior.standsStillWhileCasting(npc)) {
            if (npc instanceof Mob mob) {
                mob.getNavigation().stop();
            }

            Vec3 movement = npc.getDeltaMovement();
            npc.setDeltaMovement(0.0, movement.y, 0.0);
        }

        int remaining = state.magic.getCastDurationRemaining();

        if (state.castType == CastType.CONTINUOUS && remaining % 10 == 0) {
            try {
                spell.onCast(npc.level(), state.spellLevel, npc, CastSource.MOB, state.magic);
            } catch (RuntimeException exception) {
                NpcSpellbind.LOGGER.error(
                        "Continuous spell {} failed for NPC {}",
                        spell.getSpellId(),
                        npc.getUUID(),
                        exception
                );

                cancelCast(npc, state);
                return;
            }
        }

        if (remaining <= 0) {
            finishCast(npc, state);
            return;
        }

        state.magic.handleCastDuration();

        if (state.magic.isCasting()) {
            try {
                ICastData castData = state.magic.getAdditionalCastData();
                LivingEntity aimTarget = targetById(npc, state.targetEntityId);

                if (castData instanceof CastingMobAimingData aim && aimTarget != null) {
                    aim.updateAim(
                            aimTarget,
                            state.channelTicks % 20 == 0 ? 1.0f : 0.35f
                    );
                }

                spell.onServerCastTick(
                        npc.level(),
                        state.spellLevel,
                        npc,
                        state.magic
                );
            } catch (RuntimeException exception) {
                NpcSpellbind.LOGGER.error(
                        "Channelled spell {} failed during its tick for NPC {}",
                        spell.getSpellId(),
                        npc.getUUID(),
                        exception
                );

                cancelCast(npc, state);
                return;
            }
        }

        if (!state.magic.isCasting()) {
            clearCastState(npc, state);
            return;
        }

        LivingEntity target = targetById(npc, state.targetEntityId);

        if (target != null) {
            faceTarget(npc, target);
        }

        state.channelTicks++;

        int swingInterval = state.castType == CastType.LONG ? 20 : 10;

        if (state.channelTicks % swingInterval == 0) {
            npc.swing(InteractionHand.MAIN_HAND, true);
        }

        try {
            spawnChargeAura(npc, spell);
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.debug(
                    "Could not spawn charging particles for NPC {}",
                    npc.getUUID(),
                    exception
            );
        }
    }

    private void applyMobCastData(
            LivingEntity npc,
            CasterState state,
            AbstractSpell spell,
            LivingEntity target
    ) {
        if (spell == SpellRegistry.TELEPORT_SPELL.get()
                || spell == SpellRegistry.FROST_STEP_SPELL.get()) {
            setTeleportLocationBehindTarget(npc, state, target, 10);
        } else if (spell == SpellRegistry.BLOOD_STEP_SPELL.get()) {
            setTeleportLocationBehindTarget(npc, state, target, 3);
        } else if (spell == SpellRegistry.BURNING_DASH_SPELL.get()) {
            state.magic.setAdditionalCastData(
                    new BurningDashSpell.BurningDashDirectionOverrideCastData()
            );
        } else if (spell == SpellRegistry.RAY_OF_SIPHONING_SPELL.get()) {
            state.magic.setAdditionalCastData(new CastingMobAimingData());
        }
    }

    private void setTeleportLocationBehindTarget(
            LivingEntity npc,
            CasterState state,
            LivingEntity target,
            int distance
    ) {
        Level level = npc.level();

        if (target == null) {
            state.magic.setAdditionalCastData(
                    new TeleportSpell.TeleportData(npc.position())
            );
            return;
        }

        Vec3 teleportPos = target.position();
        boolean foundSafePosition = false;

        for (int i = 0; i < 24; i++) {
            Vec3 randomness = Utils.getRandomVec3(0.15f * i).multiply(1, 0, 1);

            Vec3 candidate = target.position().subtract(
                    new Vec3(0, 0, distance / (float) (i / 7 + 1)).yRot(
                            -(target.getYRot() + i * 45) * Mth.DEG_TO_RAD
                    )
            ).add(randomness);

            teleportPos = Utils.moveToRelativeGroundLevel(level, candidate, 5).add(0, 0.1, 0);
            AABB movedBox = npc.getBoundingBox().move(teleportPos.subtract(npc.position()));

            if (!level.collidesWithSuffocatingBlock(npc, movedBox.inflate(-0.05f))) {
                foundSafePosition = true;
                break;
            }
        }

        state.magic.setAdditionalCastData(
                new TeleportSpell.TeleportData(foundSafePosition ? teleportPos : npc.position())
        );
    }

    private void finishCast(LivingEntity npc, CasterState state) {
        AbstractSpell spell = state.spell;
        int spellLevel = state.spellLevel;
        int slot = state.spellSlot;

        LivingEntity target = targetById(npc, state.targetEntityId);

        if (target != null) {
            faceTarget(npc, target);
        }

        boolean castSucceeded = true;

        if (state.castType == CastType.LONG || state.castType == CastType.INSTANT) {
            try {
                spell.onCast(npc.level(), spellLevel, npc, CastSource.MOB, state.magic);
            } catch (RuntimeException exception) {
                NpcSpellbind.LOGGER.error(
                        "Spell {} failed when released by NPC {}",
                        spell.getSpellId(),
                        npc.getUUID(),
                        exception
                );

                castSucceeded = false;
            }
        }

        boolean completed = completeSpell(npc, state, spell, spellLevel, !castSucceeded);

        if (slot == SUMMON && castSucceeded && completed) {
            removePreviousSummons(npc, state.summonsToReplace);
        }

        if (slot >= 0 && slot < state.cooldowns.length) {
            state.cooldowns[slot] = castSucceeded && completed
                    ? cooldownFor(npc, spell)
                    : 40;
        }

        clearCastState(npc, state);
        npc.swing(InteractionHand.MAIN_HAND, true);
    }

    private void cancelCast(LivingEntity npc, CasterState state) {
        cancelCast(npc, state, false);
    }

    private void cancelCast(
            LivingEntity npc,
            CasterState state,
            boolean applySpellCooldown
    ) {
        AbstractSpell spell = state.spell;

        if (spell != null) {
            int slot = state.spellSlot;

            completeSpell(npc, state, spell, state.spellLevel, true);

            if (slot >= 0 && slot < state.cooldowns.length) {
                state.cooldowns[slot] = applySpellCooldown
                        ? cooldownFor(npc, spell)
                        : 40;
            }
        } else {
            state.magic.resetCastingState();
        }

        clearCastState(npc, state);
    }

    private boolean completeSpell(
            LivingEntity npc,
            CasterState state,
            AbstractSpell spell,
            int spellLevel,
            boolean cancelled
    ) {
        boolean completed = true;

        try {
            spell.onServerCastComplete(
                    npc.level(),
                    spellLevel,
                    npc,
                    state.magic,
                    cancelled
            );
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.error(
                    "Completion callback failed for spell {} on NPC {}",
                    spell.getSpellId(),
                    npc.getUUID(),
                    exception
            );

            completed = false;
        } finally {
            if (state.magic.isCasting()) {
                state.magic.resetCastingState();
            }
        }

        return completed;
    }

    private void clearCastState(LivingEntity npc, CasterState state) {
        AbstractSpell spell = state.spell;

        if (spell == null) {
            return;
        }

        if (spell == SpellRegistry.RAY_OF_SIPHONING_SPELL.get()) {
            sendBeamState(npc, 0, state.targetX, state.targetY, state.targetZ, false);
        }

        npc.setShiftKeyDown(state.wasShiftKeyDown);

        state.spell = null;
        state.castType = null;
        state.spellLevel = 0;
        state.spellSlot = -1;
        state.channelTicks = 0;
        state.targetEntityId = -1;
        state.targetX = 0;
        state.targetY = 0;
        state.targetZ = 0;
        state.summonsToReplace = List.of();
    }

    private void sendBeamState(
            LivingEntity npc,
            int durationTicks,
            double targetX,
            double targetY,
            double targetZ,
            boolean active
    ) {
        try {
            PacketDistributor.sendToPlayersTrackingEntity(
                    npc,
                    new NpcBeamPacket(
                            npc.getId(),
                            targetX,
                            targetY,
                            targetZ,
                            durationTicks,
                            active
                    )
            );
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.warn(
                    "Could not update the spell beam for NPC {}",
                    npc.getUUID(),
                    exception
            );
        }
    }

    private void spawnChargeAura(LivingEntity npc, AbstractSpell spell) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }

        Vector3f color = spell.getSchoolType().getTargetingColor();
        Vec3 eye = npc.getEyePosition();

        for (int i = 0; i < 2; i++) {
            double offsetX = (npc.getRandom().nextDouble() - 0.5) * 0.5;
            double offsetY = npc.getRandom().nextDouble() * 0.6;
            double offsetZ = (npc.getRandom().nextDouble() - 0.5) * 0.5;

            level.sendParticles(
                    new DustParticleOptions(color, 0.8f),
                    eye.x + offsetX,
                    eye.y + offsetY,
                    eye.z + offsetZ,
                    1,
                    0.0,
                    0.02,
                    0.0,
                    0.05
            );
        }
    }

    private List<Entity> getOwnedSummons(LivingEntity npc) {
        if (!(npc.level() instanceof ServerLevel serverLevel)) {
            return List.of();
        }

        List<Entity> ownedSummons = new ArrayList<>();

        for (Entity entity : serverLevel.getAllEntities()) {
            if (!entity.isAlive() || !(entity instanceof IMagicSummon summon)) {
                continue;
            }

            Entity owner = summon.getSummoner();

            if (owner != null
                    && owner.getUUID().equals(npc.getUUID())
                    && owner.level() == serverLevel) {
                ownedSummons.add(entity);
            }
        }

        return ownedSummons;
    }

    private void removePreviousSummons(LivingEntity npc, List<Entity> previousSummons) {
        if (previousSummons.isEmpty()
                || !(npc.level() instanceof ServerLevel serverLevel)) {
            return;
        }

        boolean removedAny = false;

        for (Entity entity : previousSummons) {
            if (!entity.isAlive()
                    || entity.level() != serverLevel
                    || !(entity instanceof IMagicSummon summon)) {
                continue;
            }

            Entity owner = summon.getSummoner();

            if (owner != null && owner.getUUID().equals(npc.getUUID())) {
                entity.discard();
                removedAny = true;
            }
        }

        if (removedAny) {
            summonScanTimes.remove(serverLevel);
            summonersWithLivingSummons.remove(serverLevel);
        }
    }

    private boolean hasLivingSummons(LivingEntity npc) {
        if (!(npc.level() instanceof ServerLevel serverLevel)) {
            return false;
        }

        long gameTime = serverLevel.getGameTime();
        Long lastScan = summonScanTimes.get(serverLevel);

        if (lastScan == null || gameTime - lastScan >= 20) {
            Set<UUID> ownersWithSummons = new HashSet<>();

            for (Entity entity : serverLevel.getAllEntities()) {
                if (entity.isAlive() && entity instanceof IMagicSummon summon) {
                    Entity owner = summon.getSummoner();

                    if (owner instanceof LivingEntity livingOwner
                            && livingOwner.level() == serverLevel) {
                        ownersWithSummons.add(livingOwner.getUUID());
                    }
                }
            }

            summonersWithLivingSummons.put(serverLevel, ownersWithSummons);
            summonScanTimes.put(serverLevel, gameTime);
        }

        return summonersWithLivingSummons.getOrDefault(serverLevel, Set.of())
                .contains(npc.getUUID());
    }

    private int cooldownFor(LivingEntity npc, AbstractSpell spell) {
        return Math.max(
                60,
                Math.min(
                        300,
                        Utils.applyCooldownReduction(spell.getSpellCooldown(), npc)
                )
        );
    }

    private boolean hasUsableScroll(NonNullList<ItemStack> scrolls) {
        for (ItemStack scroll : scrolls) {
            if (scroll.isEmpty()
                    || !NpcSpellStore.isScroll(scroll)
                    || SpellSlotType.ofScroll(scroll) == null
                    || SpellSlotType.isManualOnly(scroll)) {
                continue;
            }

            SpellData data = SpellSlotType.spellOf(scroll);

            if (data != null && data.getSpell() != null) {
                return true;
            }
        }

        return false;
    }

    private LivingEntity pickTarget(
            LivingEntity npc,
            CasterState state,
            List<Predicate<LivingEntity>> rules
    ) {
        if (rules.isEmpty()) {
            return null;
        }

        double range = NpcSpellStore.getRange(npc);

        if (state.cachedTargetId >= 0 && npc.tickCount < state.cacheUntilTick) {
            LivingEntity cached = targetById(npc, state.cachedTargetId);

            if (cached != null
                    && npc.distanceToSqr(cached) <= range * range
                    && NpcTargetRules.isValidTarget(npc, cached, rules)
                    && npc.hasLineOfSight(cached)) {
                return cached;
            }
        }

        LivingEntity target = scanForTarget(npc, rules);

        state.cachedTargetId = target == null ? -1 : target.getId();
        state.cacheUntilTick = npc.tickCount + 30;

        return target;
    }

    private LivingEntity scanForTarget(
            LivingEntity npc,
            List<Predicate<LivingEntity>> rules
    ) {
        double range = NpcSpellStore.getRange(npc);
        AABB searchBox = npc.getBoundingBox().inflate(range, range, range);

        List<LivingEntity> candidates = npc.level().getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity != npc
                        && entity.isAlive()
                        && entity.distanceToSqr(npc) <= range * range
                        && NpcTargetRules.isValidTarget(npc, entity, rules)
        );

        candidates.sort((first, second) -> Double.compare(
                first.distanceToSqr(npc),
                second.distanceToSqr(npc)
        ));

        for (LivingEntity candidate : candidates) {
            if (npc.hasLineOfSight(candidate)) {
                return candidate;
            }
        }

        return null;
    }

    private LivingEntity threatOf(
            LivingEntity npc,
            List<Predicate<LivingEntity>> rules
    ) {
        LivingEntity attacker = npc.getLastHurtByMob();
        int ticksSinceAttack = npc.tickCount - npc.getLastHurtByMobTimestamp();

        if (attacker != null
                && attacker.isAlive()
                && attacker != npc
                && ticksSinceAttack >= 0
                && ticksSinceAttack < 100
                && attacker.distanceToSqr(npc) < 256.0) {
            return attacker;
        }

        if (rules.isEmpty()) {
            return null;
        }

        AABB searchBox = npc.getBoundingBox().inflate(8.0, 4.0, 8.0);

        List<LivingEntity> nearby = npc.level().getEntitiesOfClass(
                LivingEntity.class,
                searchBox,
                entity -> entity != npc
                        && entity.isAlive()
                        && NpcTargetRules.isValidTarget(npc, entity, rules)
        );

        LivingEntity closest = null;
        double closestDistance = Double.MAX_VALUE;

        for (LivingEntity candidate : nearby) {
            double distance = candidate.distanceToSqr(npc);

            if (distance < closestDistance) {
                closest = candidate;
                closestDistance = distance;
            }
        }

        return closest;
    }

    private boolean wasRecentlyHurt(LivingEntity npc) {
        return npc.getLastHurtByMob() != null
                && npc.tickCount - npc.getLastHurtByMobTimestamp() < 100;
    }

    private LivingEntity targetById(LivingEntity npc, int entityId) {
        if (entityId < 0) {
            return null;
        }

        Entity entity = npc.level().getEntity(entityId);

        return entity instanceof LivingEntity living && living.isAlive()
                ? living
                : null;
    }

    private void faceTarget(LivingEntity npc, LivingEntity target) {
        if (npc instanceof Mob mob) {
            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        }

        double dx = target.getX() - npc.getX();
        double dz = target.getZ() - npc.getZ();
        double dy = target.getEyeY() - npc.getEyeY();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);

        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(dy, horizontalDistance) * Mth.RAD_TO_DEG);

        npc.setXRot(pitch);
        npc.setYRot(yaw);
        npc.yBodyRot = yaw;
        npc.yHeadRot = yaw;
    }

    private void faceAway(LivingEntity npc, LivingEntity threat) {
        double dx = npc.getX() - threat.getX();
        double dz = npc.getZ() - threat.getZ();

        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;

        npc.setYRot(yaw);
        npc.yBodyRot = yaw;
        npc.yHeadRot = yaw;
    }
}