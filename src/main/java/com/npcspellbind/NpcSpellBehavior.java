package com.npcspellbind;

import net.minecraft.world.entity.LivingEntity;

public final class NpcSpellBehavior {

    private static final String CANCEL_ON_DAMAGE = "npc_spellbind_cancel_on_damage";
    private static final String STAND_STILL_WHILE_CASTING = "npc_spellbind_stand_still_while_casting";
    private static final String RESET_SUMMONS_ON_RECAST = "npc_spellbind_reset_summons_on_recast";

    private NpcSpellBehavior() {
    }

    public static boolean cancelsCastingOnDamage(LivingEntity npc) {
        return npc != null && npc.getPersistentData().getBoolean(CANCEL_ON_DAMAGE);
    }

    public static boolean standsStillWhileCasting(LivingEntity npc) {
        return npc != null && npc.getPersistentData().getBoolean(STAND_STILL_WHILE_CASTING);
    }

    public static boolean resetsSummonsOnRecast(LivingEntity npc) {
        return npc != null && npc.getPersistentData().getBoolean(RESET_SUMMONS_ON_RECAST);
    }

    public static void setCancelOnDamage(LivingEntity npc, boolean enabled) {
        if (npc != null) {
            npc.getPersistentData().putBoolean(CANCEL_ON_DAMAGE, enabled);
        }
    }

    public static void setStandStillWhileCasting(LivingEntity npc, boolean enabled) {
        if (npc != null) {
            npc.getPersistentData().putBoolean(STAND_STILL_WHILE_CASTING, enabled);
        }
    }

    public static void setResetSummonsOnRecast(LivingEntity npc, boolean enabled) {
        if (npc != null) {
            npc.getPersistentData().putBoolean(RESET_SUMMONS_ON_RECAST, enabled);
        }
    }
}