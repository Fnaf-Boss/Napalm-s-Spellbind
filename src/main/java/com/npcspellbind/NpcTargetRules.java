package com.npcspellbind;

import de.markusbordihn.easynpc.data.objective.ObjectiveDataEntry;
import de.markusbordihn.easynpc.data.objective.ObjectiveDataSet;
import de.markusbordihn.easynpc.data.objective.ObjectiveType;
import de.markusbordihn.easynpc.entity.easynpc.data.FactionDataCapable;
import de.markusbordihn.easynpc.entity.easynpc.data.ObjectiveDataCapable;
import de.markusbordihn.easynpc.entity.easynpc.data.OwnerDataCapable;
import de.markusbordihn.easynpc.handler.FactionHandler;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Restricts spell targeting to what the NPC's EasyNPC ATTACK_* objectives list.
 * Each rule mirrors EasyNPC's own target factories (same classes, same checks:
 * exact name match, scoreboard entity tags, scoreboard teams, faction hostility
 * via FactionHandler, allied exclusion where EasyNPC applies it).
 * No attack objectives means no offensive casting.
 */
public class NpcTargetRules {

    public static List<Predicate<LivingEntity>> allowedTargetPredicates(LivingEntity npc) {
        List<Predicate<LivingEntity>> rules = new ArrayList<>();
        ObjectiveDataSet set = objectiveSetOf(npc);
        if (set == null || !set.hasObjectives()) {
            return rules;
        }
        for (ObjectiveDataEntry entry : set.getObjectives()) {
            if (entry == null || entry.getType() == null) {
                continue;
            }
            Predicate<LivingEntity> rule = ruleFor(npc, entry);
            if (rule != null) {
                rules.add(rule);
            }
        }
        return rules;
    }

    private static ObjectiveDataSet objectiveSetOf(LivingEntity npc) {
        try {
            if (npc instanceof ObjectiveDataCapable<?> capable) {
                return capable.getObjectiveDataSet();
            }
        } catch (Exception t) {
            NpcSpellbind.LOGGER.warn("Could not read EasyNPC objectives", t);
        }
        return null;
    }

    private static Predicate<LivingEntity> ruleFor(LivingEntity npc, ObjectiveDataEntry entry) {
        ObjectiveType type = entry.getType();
        // Plain-class rules mirror NearestAttackableTargetFactory registrations.
        if (type == ObjectiveType.ATTACK_MONSTER) {
            return c -> c instanceof Monster;
        }
        if (type == ObjectiveType.ATTACK_ANIMAL) {
            return c -> c instanceof Animal;
        }
        if (type == ObjectiveType.ATTACK_PLAYER) {
            return NpcTargetRules::isAttackablePlayer;
        }
        if (type == ObjectiveType.ATTACK_VILLAGER) {
            return c -> c instanceof AbstractVillager;
        }
        if (type == ObjectiveType.ATTACK_PLAYER_WITHOUT_OWNER) {
            // Mirrors EasyNPC: no owner data means this rule matches nothing.
            LivingEntity owner = ownerOf(npc);
            boolean hasOwnerData = npc instanceof OwnerDataCapable;
            if (!hasOwnerData) {
                return c -> false;
            }
            return c -> isAttackablePlayer(c) && c != owner;
        }
        if (type == ObjectiveType.ATTACK_MOB) {
            return c -> c instanceof Enemy;
        }
        if (type == ObjectiveType.ATTACK_MOB_WITHOUT_CREEPER) {
            return c -> c instanceof Enemy && !(c instanceof Creeper);
        }
        // Target factories below mirror EasyNPC's predicates including its
        // allied exclusion (!mob.isAlliedTo).
        if (type == ObjectiveType.ATTACK_HOSTILE_FACTIONS) {
            String faction = factionNameOf(npc);
            if (faction == null || faction.isEmpty()) {
                return c -> false;
            }
            return c -> !alliedTo(npc, c) && FactionHandler.isHostile(faction, c);
        }
        if (type == ObjectiveType.ATTACK_PLAYER_BY_NAME) {
            String name;
            try {
                name = entry.getTargetPlayerName();
            } catch (Exception t) {
                return null;
            }
            if (name == null || name.isEmpty()) {
                return null;
            }
            return c -> isAttackablePlayer(c) && c.getName().getString().equals(name)
                    && !alliedTo(npc, c);
        }
        if (type == ObjectiveType.ATTACK_ENTITY_BY_TEAM) {
            String team;
            try {
                team = entry.getTargetTeamName();
            } catch (Exception t) {
                return null;
            }
            if (team == null || team.isEmpty()) {
                return null;
            }
            return c -> c.getTeam() != null && c.getTeam().getName().equals(team)
                    && !alliedTo(npc, c);
        }
        if (type == ObjectiveType.ATTACK_ENTITY_BY_TAG) {
            String tag;
            try {
                tag = entry.getTargetEntityTag();
            } catch (Exception t) {
                return null;
            }
            if (tag == null || tag.isEmpty()) {
                return null;
            }
            // EasyNPC compares scoreboard entity tags (not type tags).
            return c -> c.getTags().contains(tag) && !alliedTo(npc, c);
        }
        if (type == ObjectiveType.ATTACK_ENTITY_BY_UUID) {
            UUID id;
            try {
                id = entry.getTargetEntityUUID();
            } catch (Exception t) {
                return null;
            }
            if (id == null) {
                return null;
            }
            return c -> c.getUUID().equals(id) && !alliedTo(npc, c);
        }
        return null;
    }

    private static boolean alliedTo(LivingEntity npc, LivingEntity candidate) {
        try {
            return npc instanceof Mob mob && mob.isAlliedTo(candidate);
        } catch (Exception t) {
            return false;
        }
    }

    private static LivingEntity ownerOf(LivingEntity npc) {
        try {
            if (npc instanceof OwnerDataCapable<?> owned) {
                return owned.getOwner();
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    static String factionNameOf(LivingEntity npc) {
        try {
            if (npc instanceof FactionDataCapable<?> factional) {
                return factional.getFactionName();
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static boolean isAttackablePlayer(LivingEntity c) {
        if (!(c instanceof Player p)) {
            return false;
        }
        return !p.isCreative() && !p.isSpectator();
    }

    public static boolean isValidTarget(LivingEntity npc, Entity candidate, List<Predicate<LivingEntity>> rules) {
        if (!(candidate instanceof LivingEntity living) || !living.isAlive()) {
            return false;
        }
        if (living == npc || living.isSpectator()) {
            return false;
        }
        if (living instanceof Player p && (p.isCreative() || p.isSpectator())) {
            return false;
        }
        if (isAlliedSummon(npc, living)) {
            return false;
        }
        for (Predicate<LivingEntity> rule : rules) {
            try {
                if (rule.test(living)) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        return false;
    }

    /**
     * Faction inheritance for summons: a summon belongs to its summoner's side.
     * Our spellcasting never targets the caster's own summons, nor summons of
     * same-faction EasyNPCs. Enemy-faction (or factionless) summons that match
     * the attack objectives stay valid targets. Splash damage around the caster
     * is still governed by Iron's own ally handling (IMagicSummon).
     */
    private static boolean isAlliedSummon(LivingEntity npc, LivingEntity candidate) {
        if (!(candidate instanceof IMagicSummon summon)) {
            return false;
        }
        Entity summoner;
        try {
            summoner = summon.getSummoner();
        } catch (Exception t) {
            return false;
        }
        if (summoner == null) {
            return false;
        }
        if (summoner == npc || summoner.getUUID().equals(npc.getUUID())) {
            return true;
        }
        if (!(summoner instanceof LivingEntity livingSummoner)
                || !NpcSpellStore.isEasyNPC(livingSummoner)) {
            return false;
        }
        return sameFaction(npc, livingSummoner);
    }

    static boolean sameFaction(LivingEntity a, LivingEntity b) {
        String na = factionNameOf(a);
        String nb = factionNameOf(b);
        return !na.isEmpty() && na.equals(nb);
    }

    /**
     * Counts allied minions for the summon cap: only Iron's summons raised by
     * this NPC or by same-faction NPCs. Ambient mobs, animals and unrelated
     * entities never count.
     */
    public static int alliedMinionCount(LivingEntity npc, List<LivingEntity> nearby) {
        int count = 0;
        for (LivingEntity e : nearby) {
            if (e == npc || !e.isAlive()) {
                continue;
            }
            if (!(e instanceof IMagicSummon summon)) {
                continue;
            }
            Entity summoner;
            try {
                summoner = summon.getSummoner();
            } catch (Exception t) {
                continue;
            }
            if (summoner == null) {
                continue;
            }
            if (summoner == npc || summoner.getUUID().equals(npc.getUUID())) {
                count++;
            } else if (summoner instanceof LivingEntity livingSummoner
                    && NpcSpellStore.isEasyNPC(livingSummoner)
                    && sameFaction(npc, livingSummoner)) {
                count++;
            }
        }
        return count;
    }
}
