package com.npcspellbind.network;

import com.npcspellbind.NpcSpellMenu;
import com.npcspellbind.NpcSpellbind;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record NpcSetBehaviorPacket(int option, boolean enabled) implements CustomPacketPayload {

    public static final int CANCEL_ON_DAMAGE = 0;
    public static final int STAND_STILL_WHILE_CASTING = 1;
    public static final int RESET_SUMMONS_ON_RECAST = 2;

    public static final Type<NpcSetBehaviorPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(NpcSpellbind.MODID, "set_behavior")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, NpcSetBehaviorPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT,
                    NpcSetBehaviorPacket::option,
                    ByteBufCodecs.BOOL,
                    NpcSetBehaviorPacket::enabled,
                    NpcSetBehaviorPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(
                TYPE,
                STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof NpcSpellMenu menu) {
                        menu.setBehaviorFromClient(player, packet.option(), packet.enabled());
                    }
                })
        );
    }
}