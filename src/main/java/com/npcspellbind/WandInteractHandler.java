package com.npcspellbind;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public class WandInteractHandler {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        Player player = event.getEntity();
        Entity target = event.getTarget();
        if (!(target instanceof LivingEntity living)) {
            return;
        }
        if (!NpcSpellStore.isEasyNPC(living)) {
            return;
        }
        ItemStack inHand = player.getItemInHand(event.getHand());
        boolean wandInEitherHand = inHand.getItem() instanceof SpellBindingWandItem
                || player.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof SpellBindingWandItem
                || player.getItemInHand(InteractionHand.OFF_HAND).getItem() instanceof SpellBindingWandItem;
        if (!wandInEitherHand) {
            return;
        }
        event.setCanceled(true);
        SpellBindingWandItem.openSpellMenu(player, living);
    }
}
