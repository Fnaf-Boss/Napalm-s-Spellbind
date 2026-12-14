package com.npcspellbind;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class NpcSpellConfig {

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ALLOW_SUMMON_RECASTING = BUILDER
            .comment(
                    "Allows NPCs to cast another summon spell while their previous summons are alive.",
                    "When disabled, NPCs wait until all of their own summons have died before summoning again."
            )
            .translation("npc_spellbind.configuration.allow_summon_recasting")
            .define("allowSummonRecasting", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private NpcSpellConfig() {
    }
}