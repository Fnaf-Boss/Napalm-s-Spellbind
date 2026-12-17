package com.npcspellbind;

import com.npcspellbind.network.NpcSetBehaviorPacket;

import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class NpcSpellMenu extends AbstractContainerMenu {

    public static final int IMAGE_WIDTH = 420;
    public static final int IMAGE_HEIGHT = 275;

    public static final int SLOT_X_START = 57;
    public static final int SLOT_DX = 72;
    public static final int SLOT_Y = 62;

    public static final int INV_X = 14;
    public static final int INV_Y = 129;
    public static final int HOTBAR_Y = 187;

    public static final int RANGE_PANEL_X = 205;
    public static final int RANGE_PANEL_Y = 127;
    public static final int RANGE_PANEL_WIDTH = 195;
    public static final int RANGE_PANEL_HEIGHT = 87;

    public static final int NPC_SLOT_COUNT = NpcSpellStore.SLOT_COUNT;

    private static final SpellSlotType[] SLOT_TYPES = SpellSlotType.values();

    private final Player player;
    private final int npcEntityId;
    private final ItemStackHandler spellSlots;
    private final DataSlot rangeData;
    private final DataSlot cancelOnDamageData;
    private final DataSlot standStillData;
    private final DataSlot resetSummonsData;

    private boolean loadingStoredItems;
    private boolean spellSlotsActive = true;

    public NpcSpellMenu(
            MenuType<?> type,
            int containerId,
            Inventory inventory,
            Player player,
            int npcEntityId
    ) {
        super(type, containerId);

        this.player = player;
        this.npcEntityId = npcEntityId;
        this.spellSlots = new ItemStackHandler(NPC_SLOT_COUNT) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return NpcSpellMenu.isValidForSlot(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                if (!NpcSpellMenu.this.loadingStoredItems) {
                    NpcSpellMenu.this.saveToNpc();
                }
            }
        };

        if (player.level().isClientSide) {
            this.rangeData = DataSlot.standalone();
            this.rangeData.set(NpcSpellStore.DEFAULT_RANGE);
        } else {
            this.rangeData = new DataSlot() {
                @Override
                public int get() {
                    LivingEntity npc = NpcSpellMenu.this.resolveNpc();
                    return NpcSpellStore.getRange(npc);
                }

                @Override
                public void set(int value) {
                }
            };
        }

        this.cancelOnDamageData =
                createBehaviorDataSlot(NpcSetBehaviorPacket.CANCEL_ON_DAMAGE);

        this.standStillData =
                createBehaviorDataSlot(NpcSetBehaviorPacket.STAND_STILL_WHILE_CASTING);

        this.resetSummonsData =
                createBehaviorDataSlot(NpcSetBehaviorPacket.RESET_SUMMONS_ON_RECAST);

        addDataSlot(this.rangeData);
        addDataSlot(this.cancelOnDamageData);
        addDataSlot(this.standStillData);
        addDataSlot(this.resetSummonsData);

        loadStoredItems();
        addNpcSlots();
        addPlayerInventory(inventory);
    }

    private DataSlot createBehaviorDataSlot(int option) {
        if (player.level().isClientSide) {
            return DataSlot.standalone();
        }

        return new DataSlot() {
            @Override
            public int get() {
                LivingEntity npc = NpcSpellMenu.this.resolveNpc();

                if (npc == null) {
                    return 0;
                }

                boolean enabled = switch (option) {
                    case NpcSetBehaviorPacket.CANCEL_ON_DAMAGE ->
                            NpcSpellBehavior.cancelsCastingOnDamage(npc);

                    case NpcSetBehaviorPacket.STAND_STILL_WHILE_CASTING ->
                            NpcSpellBehavior.standsStillWhileCasting(npc);

                    case NpcSetBehaviorPacket.RESET_SUMMONS_ON_RECAST ->
                            NpcSpellBehavior.resetsSummonsOnRecast(npc);

                    default -> false;
                };

                return enabled ? 1 : 0;
            }

            @Override
            public void set(int value) {
            }
        };
    }

    private void loadStoredItems() {
        LivingEntity npc = resolveNpc();

        if (npc == null || !NpcSpellStore.isEasyNPC(npc)) {
            return;
        }

        NonNullList<ItemStack> stored = NpcSpellStore.readScrolls(npc);
        loadingStoredItems = true;

        try {
            for (int slot = 0; slot < NPC_SLOT_COUNT; slot++) {
                spellSlots.setStackInSlot(slot, stored.get(slot).copy());
            }
        } finally {
            loadingStoredItems = false;
        }
    }

    private void addNpcSlots() {
        for (int slot = 0; slot < NPC_SLOT_COUNT; slot++) {
            addSlot(new SlotItemHandler(
                    spellSlots,
                    slot,
                    SLOT_X_START + slot * SLOT_DX,
                    SLOT_Y
            ) {
                @Override
                public boolean isActive() {
                    return NpcSpellMenu.this.spellSlotsActive;
                }
            });
        }
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(
                        inventory,
                        column + row * 9 + 9,
                        INV_X + column * 18,
                        INV_Y + row * 18
                ) {
                    @Override
                    public boolean isActive() {
                        return NpcSpellMenu.this.spellSlotsActive;
                    }
                });
            }
        }

        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(
                    inventory,
                    column,
                    INV_X + column * 18,
                    HOTBAR_Y
            ) {
                @Override
                public boolean isActive() {
                    return NpcSpellMenu.this.spellSlotsActive;
                }
            });
        }
    }

    public void setSpellSlotsActive(boolean active) {
        spellSlotsActive = active;
    }

    public int getRange() {
        return NpcSpellStore.clampRange(rangeData.get());
    }

    public boolean cancelsCastingOnDamage() {
        return cancelOnDamageData.get() != 0;
    }

    public boolean standsStillWhileCasting() {
        return standStillData.get() != 0;
    }

    public boolean resetsSummonsOnRecast() {
        return resetSummonsData.get() != 0;
    }

    public void setRangeFromClient(Player sender, int requestedRange) {
        if (!sender.getUUID().equals(player.getUUID())
                || sender.level().isClientSide
                || sender.containerMenu != this) {
            return;
        }

        if (!stillValid(sender)) {
            return;
        }

        LivingEntity npc = resolveNpc();

        if (npc == null || !npc.isAlive() || !NpcSpellStore.isEasyNPC(npc)) {
            NpcSpellbind.LOGGER.debug(
                    "Ignored range update for unavailable Easy NPC entity {}",
                    npcEntityId
            );
            return;
        }

        NpcSpellStore.setRange(npc, requestedRange);
        broadcastChanges();
    }

    public void setBehaviorFromClient(Player sender, int option, boolean enabled) {
        if (!sender.getUUID().equals(player.getUUID())
                || sender.level().isClientSide
                || sender.containerMenu != this) {
            return;
        }

        if (!stillValid(sender)) {
            return;
        }

        LivingEntity npc = resolveNpc();

        if (npc == null || !npc.isAlive() || !NpcSpellStore.isEasyNPC(npc)) {
            return;
        }

        if (option == NpcSetBehaviorPacket.CANCEL_ON_DAMAGE) {
            NpcSpellBehavior.setCancelOnDamage(npc, enabled);
        } else if (option == NpcSetBehaviorPacket.STAND_STILL_WHILE_CASTING) {
            NpcSpellBehavior.setStandStillWhileCasting(npc, enabled);
        } else if (option == NpcSetBehaviorPacket.RESET_SUMMONS_ON_RECAST) {
            NpcSpellBehavior.setResetSummonsOnRecast(npc, enabled);
        } else {
            return;
        }

        broadcastChanges();
    }

    public static boolean isValidForSlot(int slot, ItemStack stack) {
        if (slot < 0 || slot >= SLOT_TYPES.length
                || stack.isEmpty()
                || !NpcSpellStore.isScroll(stack)) {
            return false;
        }

        return SLOT_TYPES[slot] == SpellSlotType.ofScroll(stack);
    }

    public LivingEntity resolveNpc() {
        if (npcEntityId < 0) {
            return null;
        }

        Entity entity = player.level().getEntity(npcEntityId);
        return entity instanceof LivingEntity living ? living : null;
    }

    private void saveToNpc() {
        if (player.level().isClientSide) {
            return;
        }

        LivingEntity npc = resolveNpc();

        if (npc == null || !npc.isAlive() || !NpcSpellStore.isEasyNPC(npc)) {
            return;
        }

        NonNullList<ItemStack> stored =
                NonNullList.withSize(NPC_SLOT_COUNT, ItemStack.EMPTY);

        for (int slot = 0; slot < NPC_SLOT_COUNT; slot++) {
            stored.set(slot, spellSlots.getStackInSlot(slot).copy());
        }

        NpcSpellStore.writeScrolls(npc, stored);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        saveToNpc();
    }

    @Override
    public boolean stillValid(Player player) {
        LivingEntity npc = resolveNpc();

        if (npc == null) {
            return player.level().isClientSide;
        }

        return npc.isAlive()
                && NpcSpellStore.isEasyNPC(npc)
                && player.distanceToSqr(npc) < 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }

        Slot slot = slots.get(index);

        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved;

        if (index < NPC_SLOT_COUNT) {
            moved = moveItemStackTo(stack, NPC_SLOT_COUNT, slots.size(), true);
        } else {
            SpellSlotType type = SpellSlotType.ofScroll(stack);

            if (type == null) {
                return ItemStack.EMPTY;
            }

            int targetSlot = type.ordinal();
            moved = moveItemStackTo(stack, targetSlot, targetSlot + 1, false);
        }

        if (!moved) {
            return ItemStack.EMPTY;
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return original;
    }
}