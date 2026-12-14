package com.npcspellbind;

import com.mojang.logging.LogUtils;
import com.npcspellbind.network.NpcSetBehaviorPacket;
import com.npcspellbind.network.NpcSetRangePacket;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;

import org.slf4j.Logger;

@Mod(NpcSpellbind.MODID)
public class NpcSpellbind {

    public static final String MODID = "npc_spellbind";
    public static final Logger LOGGER = LogUtils.getLogger();

    public NpcSpellbind(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.ITEMS.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);

        modContainer.registerConfig(ModConfig.Type.SERVER, NpcSpellConfig.SPEC);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(NpcSetRangePacket::register);
        modEventBus.addListener(NpcSetBehaviorPacket::register);

        NeoForge.EVENT_BUS.register(new WandInteractHandler());
        NeoForge.EVENT_BUS.register(new NpcCasterTick());
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("NPC Spellbind loaded");
    }
}