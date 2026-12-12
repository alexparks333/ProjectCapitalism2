package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.UUID;

// Server -> client: what this player's phone shows (client/ClientPhoneData, PhoneScreen): everyone in the phone book
// but them (name, jobs as Job bits, online, unread texts from them, the last line and when, whether they added them to their
// own Contacts), whether voice works for
// them (Simple Voice Chat on the server and connected on their side), and their call: who with, its state (Phone.NONE /
// CALLING / RINGING / ACTIVE), when it was answered (millis, for the timer) and everyone else on it or being rung in
// (callPeople: who can't be added again). Each contact also says whether this player has blocked them.
public record PhoneSyncPacket(List<Entry> contacts, boolean voice, UUID callWith, String callName, int callState, long callStart,
                              List<UUID> callPeople)
    implements CustomPacketPayload {

    public record Entry(UUID id, String name, int jobs, boolean online, int unread, String last, long lastTime, boolean added, boolean blocked) {
        static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, Entry::id,
            ByteBufCodecs.STRING_UTF8, Entry::name,
            ByteBufCodecs.VAR_INT, Entry::jobs,
            ByteBufCodecs.BOOL, Entry::online,
            ByteBufCodecs.VAR_INT, Entry::unread,
            ByteBufCodecs.STRING_UTF8, Entry::last,
            ByteBufCodecs.VAR_LONG, Entry::lastTime,
            ByteBufCodecs.BOOL, Entry::added,
            ByteBufCodecs.BOOL, Entry::blocked,
            Entry::new
        );
    }

    public static final Type<PhoneSyncPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "phone_sync"));
    public static final StreamCodec<ByteBuf, PhoneSyncPacket> STREAM_CODEC = StreamCodec.composite(
        Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), PhoneSyncPacket::contacts,
        ByteBufCodecs.BOOL, PhoneSyncPacket::voice,
        UUIDUtil.STREAM_CODEC, PhoneSyncPacket::callWith,
        ByteBufCodecs.STRING_UTF8, PhoneSyncPacket::callName,
        ByteBufCodecs.VAR_INT, PhoneSyncPacket::callState,
        ByteBufCodecs.VAR_LONG, PhoneSyncPacket::callStart,
        UUIDUtil.STREAM_CODEC.apply(ByteBufCodecs.list(com.alexh.capitalism.phone.Phone.MAX_ON_CALL)), PhoneSyncPacket::callPeople,
        PhoneSyncPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
