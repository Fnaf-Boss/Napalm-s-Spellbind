package com.npcspellbind;

import io.redspace.ironsspellbooks.api.spells.SpellData;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import de.markusbordihn.easynpc.entity.easynpc.EasyNPC;

public final class NpcSpellStore {

    public static final String TAG_KEY = "npc_spellbind_spells";
    public static final String RANGE_TAG_KEY = "npc_spellbind_range";

    public static final int SLOT_COUNT = SpellSlotType.values().length;

    public static final int DEFAULT_RANGE = 16;
    public static final int MIN_RANGE = 1;
    public static final int MAX_RANGE = 128;

    private NpcSpellStore() {
    }

    public static boolean isEasyNPC(Entity entity) {
        return entity instanceof EasyNPC;
    }

    public static boolean isScroll(ItemStack stack) {
        return SpellSlotType.isScroll(stack);
    }

    public static NonNullList<ItemStack> readScrolls(LivingEntity npc) {
        NonNullList<ItemStack> scrolls = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
        if (npc == null) {
            return scrolls;
        }

        CompoundTag persistentData = npc.getPersistentData();
        if (!persistentData.contains(TAG_KEY, Tag.TAG_COMPOUND)) {
            return scrolls;
        }

        try {
            ContainerHelper.loadAllItems(
                    persistentData.getCompound(TAG_KEY),
                    scrolls,
                    npc.level().registryAccess()
            );
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.warn(
                    "Could not read stored spells for NPC {}",
                    npc.getUUID(),
                    exception
            );
        }

        return scrolls;
    }

    public static void writeScrolls(LivingEntity npc, NonNullList<ItemStack> scrolls) {
        if (npc == null || npc.level().isClientSide || !isEasyNPC(npc)) {
            return;
        }

        CompoundTag storedSpells = new CompoundTag();
        try {
            ContainerHelper.saveAllItems(
                    storedSpells,
                    scrolls,
                    npc.level().registryAccess()
            );
        } catch (RuntimeException exception) {
            NpcSpellbind.LOGGER.error(
                    "Could not save stored spells for NPC {}",
                    npc.getUUID(),
                    exception
            );
            return;
        }

        npc.getPersistentData().put(TAG_KEY, storedSpells);
    }

    public static int getRange(LivingEntity npc) {
        if (npc == null) {
            return DEFAULT_RANGE;
        }

        CompoundTag persistentData = npc.getPersistentData();
        if (!persistentData.contains(RANGE_TAG_KEY, Tag.TAG_INT)) {
            return DEFAULT_RANGE;
        }

        return clampRange(persistentData.getInt(RANGE_TAG_KEY));
    }

    public static void setRange(LivingEntity npc, int requestedRange) {
        if (npc == null || npc.level().isClientSide || !isEasyNPC(npc)) {
            return;
        }

        npc.getPersistentData().putInt(RANGE_TAG_KEY, clampRange(requestedRange));
    }

    public static int clampRange(int range) {
        return Math.max(MIN_RANGE, Math.min(MAX_RANGE, range));
    }

    public static boolean hasAnySpell(LivingEntity npc) {
        for (ItemStack scroll : readScrolls(npc)) {
            if (scroll.isEmpty() || !isScroll(scroll)) {
                continue;
            }

            SpellData spellData = SpellSlotType.spellOf(scroll);
            if (spellData != null && spellData.getSpell() != null) {
                return true;
            }
        }

        return false;
    }
}