package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server: a piece of this player's voice chat traffic (Simple Voice Chat's bytes, as they'd have gone over
// its UDP port), carried on the game connection instead (phone/VoiceTunnel, Phone.md > Voice). Handled on the network
// thread, not the game thread, so voice never waits for a tick.
public record VoiceUpPacket(byte[] data) implements CustomPacketPayload {

    public static final Type<VoiceUpPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "voice_up"));
    public static final StreamCodec<ByteBuf, VoiceUpPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.byteArray(4096), VoiceUpPacket::data,
        VoiceUpPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
