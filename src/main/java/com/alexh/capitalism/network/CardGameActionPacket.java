package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// Client -> server, from the card table's screen (client/CardGameScreen). The server checks it all (cards/CardGame.act):
//   PLAY: the hand's card `a`; `b`: a unit's board position, an item's spot, a spell's target side (0 you, 1 Shellby,
//         -1 none); `c`: a spell's target unit (-1 the player)
//   ATTACK: your unit `a` attacks Shellby's unit `b` (or Shellby himself, b = -1)
//   END_TURN, LEAVE (the table)
//   CHOOSE: the waiting pick (cards/CardGame.choose): the Lost Miner's `a` to play, `b` to draw (of its cards); the
//           Endless Minecart's `a` to keep; a free card's target: side `a`, unit `b` (-1 a player)
//   GET_UP: Esc on the waiting screen (client/CardTableWaitScreen): up from a PvP table you sat down at
public record CardGameActionPacket(int action, int a, int b, int c) implements CustomPacketPayload {

    public static final int PLAY = 0, ATTACK = 1, END_TURN = 2, LEAVE = 3, GET_UP = 4, CHOOSE = 5;

    public static final Type<CardGameActionPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_game_action"));
    public static final StreamCodec<ByteBuf, CardGameActionPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, CardGameActionPacket::action,
        ByteBufCodecs.VAR_INT, CardGameActionPacket::a,
        ByteBufCodecs.VAR_INT, CardGameActionPacket::b,
        ByteBufCodecs.VAR_INT, CardGameActionPacket::c,
        CardGameActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
