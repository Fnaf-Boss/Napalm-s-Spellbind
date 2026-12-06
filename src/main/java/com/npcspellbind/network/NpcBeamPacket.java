package com.npcspellbind.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server -> client: an NPC's beam-spell casting state. Includes the target
 * position so the client can draw the beam accurately without depending on
 * Iron's client-side MagicData attachments (which we never sync for NPCs).
 */
public record NpcBeamPacket(int entityId, double targetX, double targetY, double targetZ,
                            int durationTicks, boolean active)
        implements CustomPacketPayload {
    public static final Type<NpcBeamPacket> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("npc_spellbind", "npc_beam"));
    public static final StreamCodec<ByteBuf, NpcBeamPacket> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, NpcBeamPacket::entityId,
            ByteBufCodecs.DOUBLE, NpcBeamPacket::targetX,
            ByteBufCodecs.DOUBLE, NpcBeamPacket::targetY,
            ByteBufCodecs.DOUBLE, NpcBeamPacket::targetZ,
            ByteBufCodecs.INT, NpcBeamPacket::durationTicks,
            ByteBufCodecs.BOOL, NpcBeamPacket::active,
            NpcBeamPacket::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
