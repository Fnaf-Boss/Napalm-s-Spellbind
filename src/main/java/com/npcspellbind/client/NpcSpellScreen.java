package com.npcspellbind.client;

import com.npcspellbind.NpcSpellMenu;
import com.npcspellbind.NpcSpellStore;
import com.npcspellbind.SpellSlotType;
import com.npcspellbind.network.NpcSetBehaviorPacket;
import com.npcspellbind.network.NpcSetRangePacket;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import net.neoforged.neoforge.network.PacketDistributor;

import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public class NpcSpellScreen extends AbstractContainerScreen<NpcSpellMenu> {

    private static final int PANEL = 0xFFC6C6C6;
    private static final int EDGE_BLACK = 0xFF000000;
    private static final int EDGE_WHITE = 0xFFFFFFFF;
    private static final int EDGE_SHADOW = 0xFF555555;
    private static final int SLOT_FILL = 0xFF8B8B8B;
    private static final int SLOT_DARK = 0xFF373737;
    private static final int SLOT_LIGHT = 0xFFFFFFFF;
    private static final int TEXT = 0x404040;

    private static final long RANGE_CONFIRMATION_TIMEOUT_MS = 5000L;

    private static final int BEHAVIOR_PANEL_X = 16;
    private static final int BEHAVIOR_PANEL_WIDTH = 388;
    private static final int BEHAVIOR_PANEL_HEIGHT = 60;

    private static final int FIRST_BEHAVIOR_PANEL_Y = 64;
    private static final int SECOND_BEHAVIOR_PANEL_Y = 133;
    private static final int THIRD_BEHAVIOR_PANEL_Y = 202;

    private static final int BEHAVIOR_BUTTON_WIDTH = 300;
    private static final int BEHAVIOR_BUTTON_HEIGHT = 18;

    private static final int BEHAVIOR_BUTTON_X =
            BEHAVIOR_PANEL_X + (BEHAVIOR_PANEL_WIDTH - BEHAVIOR_BUTTON_WIDTH) / 2;

    private static final int BEHAVIOR_BUTTON_Y =
            (BEHAVIOR_PANEL_HEIGHT - BEHAVIOR_BUTTON_HEIGHT) / 2;

    private enum Tab {
        SPELLS,
        BEHAVIOR
    }

    private Tab activeTab = Tab.SPELLS;

    private EditBox rangeField;
    private Button rangeApplyButton;
    private Button spellsTabButton;
    private Button behaviorTabButton;

    private Button cancelOnDamageButton;
    private Button standStillButton;
    private Button resetSummonsButton;

    private Integer pendingRange;
    private long pendingRangeDeadline;

    public NpcSpellScreen(NpcSpellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);

        imageWidth = NpcSpellMenu.IMAGE_WIDTH;
        imageHeight = NpcSpellMenu.IMAGE_HEIGHT;
        inventoryLabelX = NpcSpellMenu.INV_X;
        inventoryLabelY = NpcSpellMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();

        spellsTabButton = addRenderableWidget(Button.builder(
                Component.literal("Spells"),
                button -> setActiveTab(Tab.SPELLS)
        ).bounds(leftPos + 12, topPos + 22, 90, 20).build());

        behaviorTabButton = addRenderableWidget(Button.builder(
                Component.literal("Behavior"),
                button -> setActiveTab(Tab.BEHAVIOR)
        ).bounds(leftPos + 106, topPos + 22, 90, 20).build());

        int panelX = leftPos + NpcSpellMenu.RANGE_PANEL_X;
        int panelY = topPos + NpcSpellMenu.RANGE_PANEL_Y;

        rangeField = addRenderableWidget(new EditBox(
                font,
                panelX + 12,
                panelY + 31,
                62,
                20,
                Component.literal("Range")
        ));

        rangeField.setMaxLength(3);
        rangeField.setFilter(value -> value.isEmpty() || value.matches("[0-9]{0,3}"));
        rangeField.setValue(Integer.toString(menu.getRange()));

        rangeApplyButton = addRenderableWidget(Button.builder(
                Component.literal("Apply"),
                button -> submitRange()
        ).bounds(panelX + 119, panelY + 31, 64, 20).build());

        cancelOnDamageButton = addRenderableWidget(Button.builder(
                Component.literal("[ ] Taking damage cancels spellcasting"),
                button -> PacketDistributor.sendToServer(new NpcSetBehaviorPacket(
                        NpcSetBehaviorPacket.CANCEL_ON_DAMAGE,
                        !menu.cancelsCastingOnDamage()
                ))
        ).bounds(
                leftPos + BEHAVIOR_BUTTON_X,
                topPos + FIRST_BEHAVIOR_PANEL_Y + BEHAVIOR_BUTTON_Y,
                BEHAVIOR_BUTTON_WIDTH,
                BEHAVIOR_BUTTON_HEIGHT
        ).build());

        standStillButton = addRenderableWidget(Button.builder(
                Component.literal("[ ] Stand still while spellcasting"),
                button -> PacketDistributor.sendToServer(new NpcSetBehaviorPacket(
                        NpcSetBehaviorPacket.STAND_STILL_WHILE_CASTING,
                        !menu.standsStillWhileCasting()
                ))
        ).bounds(
                leftPos + BEHAVIOR_BUTTON_X,
                topPos + SECOND_BEHAVIOR_PANEL_Y + BEHAVIOR_BUTTON_Y,
                BEHAVIOR_BUTTON_WIDTH,
                BEHAVIOR_BUTTON_HEIGHT
        ).build());

        resetSummonsButton = addRenderableWidget(Button.builder(
                Component.literal("[ ] Recasting summon spell resets all summons"),
                button -> PacketDistributor.sendToServer(new NpcSetBehaviorPacket(
                        NpcSetBehaviorPacket.RESET_SUMMONS_ON_RECAST,
                        !menu.resetsSummonsOnRecast()
                ))
        ).bounds(
                leftPos + BEHAVIOR_BUTTON_X,
                topPos + THIRD_BEHAVIOR_PANEL_Y + BEHAVIOR_BUTTON_Y,
                BEHAVIOR_BUTTON_WIDTH,
                BEHAVIOR_BUTTON_HEIGHT
        ).build());

        setActiveTab(Tab.SPELLS);
    }

    private void setActiveTab(Tab tab) {
        activeTab = tab;
        menu.setSpellSlotsActive(tab == Tab.SPELLS);

        if (spellsTabButton != null) {
            spellsTabButton.active = tab != Tab.SPELLS;
        }

        if (behaviorTabButton != null) {
            behaviorTabButton.active = tab != Tab.BEHAVIOR;
        }

        if (rangeField != null) {
            rangeField.visible = tab == Tab.SPELLS;
        }

        if (rangeApplyButton != null) {
            rangeApplyButton.visible = tab == Tab.SPELLS;
        }

        if (cancelOnDamageButton != null) {
            cancelOnDamageButton.visible = tab == Tab.BEHAVIOR;
        }

        if (standStillButton != null) {
            standStillButton.visible = tab == Tab.BEHAVIOR;
        }

        if (resetSummonsButton != null) {
            resetSummonsButton.visible = tab == Tab.BEHAVIOR;
        }
    }

    private void submitRange() {
        if (rangeField == null) {
            return;
        }

        String value = rangeField.getValue().trim();

        if (value.isEmpty()) {
            return;
        }

        try {
            int range = NpcSpellStore.clampRange(Integer.parseInt(value));

            pendingRange = range;
            pendingRangeDeadline =
                    System.currentTimeMillis() + RANGE_CONFIRMATION_TIMEOUT_MS;

            rangeField.setValue(Integer.toString(range));
            PacketDistributor.sendToServer(new NpcSetRangePacket(range));
        } catch (NumberFormatException ignored) {
            rangeField.setValue(Integer.toString(menu.getRange()));
            pendingRange = null;
        }
    }

    private void synchronizeRangeField() {
        if (rangeField == null || activeTab != Tab.SPELLS) {
            return;
        }

        int serverRange = menu.getRange();

        if (pendingRange != null) {
            if (serverRange == pendingRange
                    || System.currentTimeMillis() >= pendingRangeDeadline) {
                pendingRange = null;
            } else {
                return;
            }
        }

        if (!rangeField.isFocused()) {
            String value = Integer.toString(serverRange);

            if (!rangeField.getValue().equals(value)) {
                rangeField.setValue(value);
            }
        }
    }

    private void updateBehaviorLabels() {
        if (cancelOnDamageButton != null) {
            String prefix = menu.cancelsCastingOnDamage() ? "[x] " : "[ ] ";

            cancelOnDamageButton.setMessage(Component.literal(
                    prefix + "Taking damage cancels spellcasting"
            ));
        }

        if (standStillButton != null) {
            String prefix = menu.standsStillWhileCasting() ? "[x] " : "[ ] ";

            standStillButton.setMessage(Component.literal(
                    prefix + "Stand still while spellcasting"
            ));
        }

        if (resetSummonsButton != null) {
            String prefix = menu.resetsSummonsOnRecast() ? "[x] " : "[ ] ";

            resetSummonsButton.setMessage(Component.literal(
                    prefix + "Recasting summon spell resets all summons"
            ));
        }
    }

    @Override
    protected void renderBg(GuiGraphics gfx, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;

        gfx.fill(x, y, x + imageWidth, y + imageHeight, PANEL);
        gfx.fill(x, y, x + imageWidth, y + 1, EDGE_BLACK);
        gfx.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, EDGE_BLACK);
        gfx.fill(x, y, x + 1, y + imageHeight, EDGE_BLACK);
        gfx.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, EDGE_BLACK);

        gfx.fill(x + 2, y + 1, x + imageWidth - 1, y + 2, EDGE_WHITE);
        gfx.fill(x + 1, y + 2, x + 2, y + imageHeight - 1, EDGE_WHITE);
        gfx.fill(x + imageWidth - 3, y + 1, x + imageWidth - 1, y + imageHeight - 1, EDGE_SHADOW);
        gfx.fill(x + 1, y + imageHeight - 3, x + imageWidth - 1, y + imageHeight - 1, EDGE_SHADOW);

        if (activeTab == Tab.SPELLS) {
            for (Slot slot : menu.slots) {
                drawSlotFrame(gfx, x + slot.x, y + slot.y);
            }

            drawPanel(
                    gfx,
                    x + NpcSpellMenu.RANGE_PANEL_X,
                    y + NpcSpellMenu.RANGE_PANEL_Y,
                    NpcSpellMenu.RANGE_PANEL_WIDTH,
                    NpcSpellMenu.RANGE_PANEL_HEIGHT
            );
        } else {
            drawPanel(
                    gfx,
                    x + BEHAVIOR_PANEL_X,
                    y + FIRST_BEHAVIOR_PANEL_Y,
                    BEHAVIOR_PANEL_WIDTH,
                    BEHAVIOR_PANEL_HEIGHT
            );

            drawPanel(
                    gfx,
                    x + BEHAVIOR_PANEL_X,
                    y + SECOND_BEHAVIOR_PANEL_Y,
                    BEHAVIOR_PANEL_WIDTH,
                    BEHAVIOR_PANEL_HEIGHT
            );

            drawPanel(
                    gfx,
                    x + BEHAVIOR_PANEL_X,
                    y + THIRD_BEHAVIOR_PANEL_Y,
                    BEHAVIOR_PANEL_WIDTH,
                    BEHAVIOR_PANEL_HEIGHT
            );
        }
    }

    private static void drawPanel(GuiGraphics gfx, int x, int y, int width, int height) {
        gfx.fill(x, y, x + width, y + height, PANEL);
        gfx.fill(x, y, x + width, y + 1, EDGE_BLACK);
        gfx.fill(x, y, x + 1, y + height, EDGE_BLACK);
        gfx.fill(x + 1, y + 1, x + width - 1, y + 2, EDGE_WHITE);
        gfx.fill(x + width - 2, y + 1, x + width - 1, y + height - 1, EDGE_SHADOW);
        gfx.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, EDGE_SHADOW);
    }

    private static void drawSlotFrame(GuiGraphics gfx, int x, int y) {
        gfx.fill(x, y, x + 18, y + 1, SLOT_DARK);
        gfx.fill(x, y, x + 1, y + 18, SLOT_DARK);
        gfx.fill(x + 1, y + 1, x + 17, y + 17, SLOT_FILL);
        gfx.fill(x + 17, y + 1, x + 18, y + 17, SLOT_LIGHT);
        gfx.fill(x + 1, y + 17, x + 18, y + 18, SLOT_LIGHT);
    }

    @Override
    public void render(GuiGraphics gfx, int mouseX, int mouseY, float partialTick) {
        synchronizeRangeField();
        updateBehaviorLabels();

        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawString(font, title, 8, 6, TEXT, false);

        if (activeTab == Tab.SPELLS) {
            gfx.drawString(
                    font,
                    Component.translatable("container.inventory"),
                    inventoryLabelX,
                    inventoryLabelY,
                    TEXT,
                    false
            );

            SpellSlotType[] types = SpellSlotType.values();

            for (int i = 0; i < types.length; i++) {
                String name = types[i].name().toLowerCase(Locale.ROOT);
                String label = Character.toUpperCase(name.charAt(0)) + name.substring(1);

                int centerX = NpcSpellMenu.SLOT_X_START + i * NpcSpellMenu.SLOT_DX + 9;
                int labelY = NpcSpellMenu.SLOT_Y - font.lineHeight;

                gfx.drawString(
                        font,
                        label,
                        centerX - font.width(label) / 2,
                        labelY,
                        TEXT,
                        false
                );
            }

            gfx.drawString(
                    font,
                    "Range (1-128):",
                    NpcSpellMenu.RANGE_PANEL_X + 12,
                    NpcSpellMenu.RANGE_PANEL_Y + 12,
                    TEXT,
                    false
            );

            gfx.drawString(
                    font,
                    "blocks",
                    NpcSpellMenu.RANGE_PANEL_X + 80,
                    NpcSpellMenu.RANGE_PANEL_Y + 37,
                    TEXT,
                    false
            );
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (activeTab == Tab.SPELLS
                && rangeField != null
                && rangeField.isFocused()
                && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            submitRange();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}