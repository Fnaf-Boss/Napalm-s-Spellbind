package com.npcspellbind;

import com.npcspellbind.client.NpcBeamRenderer;
import com.npcspellbind.client.NpcSpellScreen;
import com.npcspellbind.network.NpcBeamPacket;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(value = NpcSpellbind.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(
        modid = NpcSpellbind.MODID,
        value = Dist.CLIENT,
        bus = Bus.MOD
)
public class NpcSpellbindClient {

    public NpcSpellbindClient(ModContainer container) {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.NPC_SPELL_MENU.get(), NpcSpellScreen::new);
    }

    @SubscribeEvent
    public static void registerClientPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");

        registrar.playToClient(
                NpcBeamPacket.TYPE,
                NpcBeamPacket.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    if (packet.active()) {
                        NpcBeamRenderer.setBeam(
                                packet.entityId(),
                                packet.targetX(),
                                packet.targetY(),
                                packet.targetZ(),
                                packet.durationTicks()
                        );
                    } else {
                        NpcBeamRenderer.clearBeam(packet.entityId());
                    }
                })
        );
    }
}