
package com.npcspellbind;

import io.redspace.ironsspellbooks.api.item.IScroll;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public enum SpellSlotType {
    OFFENSE,
    DEFENSE,
    ESCAPE,
    SUPPORT,
    SUMMON;

    private static final Map<String, SpellSlotType> BY_ID = new HashMap<>();
    private static final Map<String, Boolean> MANUAL_ONLY = new HashMap<>();

    private static final Map<ItemStack, SpellData> SPELL_CACHE =
            Collections.synchronizedMap(new HashMap<>());

    private static final Map<ItemStack, String> SPELL_PATH_CACHE =
            Collections.synchronizedMap(new HashMap<>());

    private static final Map<ItemStack, Boolean> IS_SCROLL_CACHE =
            Collections.synchronizedMap(new HashMap<>());

    private static final long CACHE_CLEAR_INTERVAL_NANOS =
            5_000_000_000L;

    private static volatile long lastCacheClearNanos =
            System.nanoTime();

    private static void put(SpellSlotType type, String... ids) {
        for (String id : ids) {
            BY_ID.put(id, type);
        }
    }

    private static void manualOnly(String... ids) {
        for (String id : ids) {
            MANUAL_ONLY.put(id, true);
        }
    }

    static {
        put(OFFENSE,
                "acid_orb", "acupuncture", "arcane_shackle", "arrow_volley",
                "ball_lightning", "black_hole", "blaze_storm", "blight",
                "blizzard", "blood_needles", "blood_slash", "chain_creeper",
                "chain_lightning", "cone_of_cold", "creeper_revenge", "devour",
                "divine_smite", "dragon_breath", "earthquake", "eldritch_blast",
                "electrocute", "fang_strike", "fang_swirl", "fire_arrow",
                "fire_breath", "fireball", "firebolt", "firecracker",
                "firefly_swarm", "flaming_barrage", "flaming_strike",
                "frostwave", "gravity_fissure", "guiding_bolt", "gust",
                "heat_surge", "ice_block", "ice_spikes", "icicle",
                "lightning_bolt", "lightning_lance", "lob_creeper",
                "magic_arrow", "magic_missile", "magma_bomb", "poison_arrow",
                "poison_breath", "poison_splash", "raise_hell", "ray_of_frost",
                "ray_of_siphoning", "root", "sacrifice", "scorch",
                "sculk_tentacles", "shadow_slash", "shockwave", "slow",
                "snowball", "sonic_boom", "starfall", "stomp", "sunbeam",
                "telekinesis", "throw", "thunderstorm", "void_tentacles",
                "volt_strike", "wisp", "wither_skull");

        put(DEFENSE,
                "abyssal_shroud", "counterspell", "evasion", "fang_ward",
                "heartstop", "ice_tomb", "oakskin", "shield", "wall_of_fire");

        put(ESCAPE,
                "angel_wing", "ascension", "blood_step", "burning_dash",
                "frost_step", "invisibility", "pocket_dimension", "portal",
                "recall", "teleport", "thunder_step");

        put(SUPPORT,
                "blessing_of_life", "charge", "cleanse",
                "cloud_of_regeneration", "echoing_strikes", "fortify",
                "frostbite", "gluttony", "greater_heal", "haste", "heal",
                "healing_circle", "planar_sight", "spider_aspect",
                "spectral_hammer", "summon_ender_chest", "touch_dig");

        put(SUMMON,
                "raise_dead", "scapegoat", "summon_horse",
                "summon_polar_bear", "summon_swords", "summon_vex", "wololo");

        manualOnly(
                "touch_dig",
                "spectral_hammer",
                "summon_ender_chest"
        );
    }

    public static SpellSlotType ofSpellId(String namespace, String path) {
        if (path == null) {
            return null;
        }

        SpellSlotType known = BY_ID.get(path);

        if (known != null) {
            return known;
        }

        String p = path.toLowerCase(Locale.ROOT);

        if (p.contains("teleport") || p.contains("step")
                || p.contains("dash") || p.contains("recall")
                || p.contains("portal") || p.contains("pocket")
                || p.contains("ascen") || p.contains("angel_wing")
                || p.contains("invis") || p.contains("blink")
                || p.contains("escape") || p.contains("flee")) {
            return ESCAPE;
        }

        if (p.contains("summon") || p.contains("raise_")
                || p.contains("scapegoat") || p.contains("wololo") || p.contains("conjure")
                || p.contains("minion")) {
            return SUMMON;
        }

        if (p.contains("heal") || p.contains("cleanse")
                || p.contains("cure") || p.contains("fortify")
                || p.contains("haste") || p.contains("bless")
                || p.contains("regen") || p.contains("hastened")
                || p.contains("buff")) {
            return SUPPORT;
        }

        if (p.contains("shield") || p.contains("ward")
                || p.contains("evasion") || p.contains("counter")
                || p.contains("guard") || p.contains("protect")) {
            return DEFENSE;
        }

        return OFFENSE;
    }

    public static SpellData spellOf(ItemStack scroll) {
        if (scroll.isEmpty()) {
            return null;
        }

        SpellData cached = SPELL_CACHE.get(scroll);

        if (cached != null) {
            return cached;
        }

        try {
            SpellData data =
                    ISpellContainer.get(scroll).getSpellAtIndex(0);

            SPELL_CACHE.put(scroll, data);
            return data;

        } catch (Exception t) {
            return null;
        }
    }

    public static String spellPath(ItemStack scroll) {
        if (scroll.isEmpty()) {
            return null;
        }

        String cached = SPELL_PATH_CACHE.get(scroll);

        if (cached != null) {
            return cached;
        }

        try {
            SpellData data = spellOf(scroll);

            if (data == null || data.getSpell() == null) {
                return null;
            }

            String id = data.getSpell().getSpellId();

            if (id == null) {
                return null;
            }

            int slash = id.indexOf(':');

            String path = slash >= 0
                    ? id.substring(slash + 1)
                    : id;

            SPELL_PATH_CACHE.put(scroll, path);

            return path;

        } catch (Exception t) {
            return null;
        }
    }

    public static SpellSlotType ofScroll(ItemStack scroll) {
        if (scroll.isEmpty()) {
            return null;
        }

        String path = spellPath(scroll);

        if (path == null || path.equals("none")) {
            return null;
        }

        return ofSpellId(null, path);
    }

    public static boolean isManualOnly(ItemStack scroll) {
        if (scroll.isEmpty()) {
            return false;
        }

        String path = spellPath(scroll);

        return path != null && MANUAL_ONLY.getOrDefault(path, false);
    }

    public static boolean isScroll(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }

        Boolean cached = IS_SCROLL_CACHE.get(stack);

        if (cached != null) {
            return cached;
        }

        boolean result = false;

        try {
            result = stack.getItem() instanceof IScroll;
        } catch (NoClassDefFoundError ignored) {
        }

        if (!result) {
            try {
                result = ISpellContainer.isSpellContainer(stack);
            } catch (NoClassDefFoundError ignored) {
            } catch (Exception ignored) {
            }
        }

        IS_SCROLL_CACHE.put(stack, result);

        return result;
    }

    /**
     * Evicts caches every five seconds rather than after a fixed
     * number of NPC ticks.
     */
    public static void tick() {
        long now = System.nanoTime();

        if (now - lastCacheClearNanos < CACHE_CLEAR_INTERVAL_NANOS) {
            return;
        }

        synchronized (SpellSlotType.class) {
            if (now - lastCacheClearNanos < CACHE_CLEAR_INTERVAL_NANOS) {
                return;
            }

            SPELL_CACHE.clear();
            SPELL_PATH_CACHE.clear();
            IS_SCROLL_CACHE.clear();

            lastCacheClearNanos = now;
        }
    }
}
