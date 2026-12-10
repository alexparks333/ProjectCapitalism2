package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.phone.Phone;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

// Client -> server, from the phone (client/PhoneScreen): one of Phone's actions (SYNC, OPEN_THREAD, TEXT, CALL, ANSWER,
// DECLINE, HANG_UP, CALL_LINE), about `target` (a player; ignored by some) with `text` (a text or call line, else "").
// The server checks everything (phone/Phone.handle).
public record PhoneActionPacket(int action, UUID target, String text) implements CustomPacketPayload {

    public static final Type<PhoneActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phone_action"));
    public static final StreamCodec<ByteBuf, PhoneActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, PhoneActionPacket::action,
        UUIDUtil.STREAM_CODEC, PhoneActionPacket::target,
        ByteBufCodecs.stringUtf8(Phone.MAX_TEXT * 4), PhoneActionPacket::text,
        PhoneActionPacket::new
    );

    public static PhoneActionPacket of(int action) {
        return new PhoneActionPacket(action, Phone.NOBODY, "");
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
