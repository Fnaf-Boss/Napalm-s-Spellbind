package com.npcspellbind;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Right-click an EasyNPC with this wand to bind Iron's spell scrolls to it.
 * The item-level hook is a fallback; WandInteractHandler (event) takes precedence
 * so we win over EasyNPC's own config interaction.
 */
public class SpellBindingWandItem extends Item {
    public SpellBindingWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (NpcSpellStore.isEasyNPC(target)) {
            if (!player.level().isClientSide) {
                openSpellMenu(player, target);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    public static void openSpellMenu(Player player, LivingEntity npc) {
        int entityId = npc.getId();
        Component title = Component.translatable("gui.npc_spellbind.title", npc.getName().getString());
        player.openMenu(new SimpleMenuProvider(
                (containerId, inv, p) -> new NpcSpellMenu(ModMenus.NPC_SPELL_MENU.get(), containerId, inv, p, entityId),
                title));
    }
}
