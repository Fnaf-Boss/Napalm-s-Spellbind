package com.npcspellbind.client;

import com.npcspellbind.NpcSpellMenu;
import com.npcspellbind.NpcSpellStore;
import com.npcspellbind.SpellSlotType;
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

    private EditBox rangeField;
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

        addRenderableWidget(Button.builder(
                Component.literal("Apply"),
                button -> submitRange()
        ).bounds(panelX + 119, panelY + 31, 64, 20).build());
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
            pendingRangeDeadline = System.currentTimeMillis() + RANGE_CONFIRMATION_TIMEOUT_MS;
            rangeField.setValue(Integer.toString(range));
            PacketDistributor.sendToServer(new NpcSetRangePacket(range));
        } catch (NumberFormatException ignored) {
            rangeField.setValue(Integer.toString(menu.getRange()));
            pendingRange = null;
        }
    }

    private void synchronizeRangeField() {
        if (rangeField == null) {
            return;
        }

        int serverRange = menu.getRange();

        if (pendingRange != null) {
            if (serverRange == pendingRange || System.currentTimeMillis() >= pendingRangeDeadline) {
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

        for (Slot slot : menu.slots) {
            drawSlotFrame(gfx, x + slot.x, y + slot.y);
        }

        int panelX = x + NpcSpellMenu.RANGE_PANEL_X;
        int panelY = y + NpcSpellMenu.RANGE_PANEL_Y;
        int panelWidth = NpcSpellMenu.RANGE_PANEL_WIDTH;
        int panelHeight = NpcSpellMenu.RANGE_PANEL_HEIGHT;

        gfx.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL);
        gfx.fill(panelX, panelY, panelX + panelWidth, panelY + 1, EDGE_BLACK);
        gfx.fill(panelX, panelY, panelX + 1, panelY + panelHeight, EDGE_BLACK);
        gfx.fill(panelX + 1, panelY + 1, panelX + panelWidth - 1, panelY + 2, EDGE_WHITE);
        gfx.fill(panelX + panelWidth - 2, panelY + 1, panelX + panelWidth - 1,
                panelY + panelHeight - 1, EDGE_SHADOW);
        gfx.fill(panelX + 1, panelY + panelHeight - 2, panelX + panelWidth - 1,
                panelY + panelHeight - 1, EDGE_SHADOW);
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
        super.render(gfx, mouseX, mouseY, partialTick);
        renderTooltip(gfx, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics gfx, int mouseX, int mouseY) {
        gfx.drawString(font, title, 8, 6, TEXT, false);
        gfx.drawString(font, Component.translatable("container.inventory"),
                inventoryLabelX, inventoryLabelY, TEXT, false);

        SpellSlotType[] types = SpellSlotType.values();
        for (int i = 0; i < types.length; i++) {
            String name = types[i].name().toLowerCase(Locale.ROOT);
            String label = Character.toUpperCase(name.charAt(0)) + name.substring(1);
            int centerX = NpcSpellMenu.SLOT_X_START + i * NpcSpellMenu.SLOT_DX + 9;
            int labelY = NpcSpellMenu.SLOT_Y - font.lineHeight;

            gfx.drawString(font, label, centerX - font.width(label) / 2, labelY, TEXT, false);
        }

        gfx.drawString(font, "Range (1-128):", NpcSpellMenu.RANGE_PANEL_X + 12,
                NpcSpellMenu.RANGE_PANEL_Y + 12, TEXT, false);
        gfx.drawString(font, "blocks", NpcSpellMenu.RANGE_PANEL_X + 80,
                NpcSpellMenu.RANGE_PANEL_Y + 37, TEXT, false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (rangeField != null && rangeField.isFocused()
                && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            submitRange();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}