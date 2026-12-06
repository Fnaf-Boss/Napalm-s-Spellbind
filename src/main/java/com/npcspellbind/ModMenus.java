package com.npcspellbind;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, NpcSpellbind.MODID);

    // Client factory uses a dummy entity id; the server provider supplies the real one.
    // Slot contents sync server -> client automatically, so the GUI still shows real scrolls.
    public static final Supplier<MenuType<NpcSpellMenu>> NPC_SPELL_MENU = MENUS.register("npc_spell",
            () -> IMenuTypeExtension.create((containerId, inv, buf) -> new NpcSpellMenu(
                    ModMenus.NPC_SPELL_MENU.get(), containerId, inv, inv.player, -1)));
}
