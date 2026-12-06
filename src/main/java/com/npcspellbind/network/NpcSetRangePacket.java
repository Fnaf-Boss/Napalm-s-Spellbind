package com.npcspellbind.network;

import com.npcspellbind.NpcSpellMenu;
import com.npcspellbind.NpcSpellbind;

import io.netty.buffer.ByteBuf;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record NpcSetRangePacket(int range) implements CustomPacketPayload {

    public static final Type<NpcSetRangePacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("npc_spellbind", "set_npc_range")
    );

    public static final StreamCodec<ByteBuf, NpcSetRangePacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            NpcSetRangePacket::range,
            NpcSetRangePacket::new
    );

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, STREAM_CODEC, NpcSetRangePacket::handle);
    }

    private static void handle(NpcSetRangePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }

            if (player.containerMenu instanceof NpcSpellMenu menu) {
                menu.setRangeFromClient(player, packet.range());
                return;
            }

            NpcSpellbind.LOGGER.debug(
                    "Ignored NPC range update from {} because the spell menu is no longer open",
                    player.getGameProfile().getName()
            );
        });
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}