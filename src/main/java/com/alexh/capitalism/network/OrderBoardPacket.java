package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

// Server -> client: the Order Board (OrderBoard.md, orders/OrderBoard, client/OrderBoardScreen): every order up now
// (who, why, what with how much of it this player has, the pay, who filled it), this player's Ledger, the town's
// Friendship and the Orders filled standings. Sent when they open the board and after every Fill.
public record OrderBoardPacket(List<Note> notes, Ledger ledger, Town town, List<Row> top) implements CustomPacketPayload {

    // one thing an order wants: its picture, its name, how many, and how many this player has (XP: their level)
    public record Want(ItemStack icon, String name, int count, int have) {
        static final StreamCodec<RegistryFriendlyByteBuf, Want> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, Want::icon,
            ByteBufCodecs.STRING_UTF8, Want::name,
            ByteBufCodecs.VAR_INT, Want::count,
            ByteBufCodecs.VAR_INT, Want::have,
            Want::new
        );
    }

    // an order: shop is "" for an everyday one (else it's a Big Order from that Friendsville shop); filledBy "" if open
    public record Note(String requester, String reason, String shop, List<Want> wants, long pay, String filledBy) {
        static final StreamCodec<RegistryFriendlyByteBuf, Note> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Note::requester,
            ByteBufCodecs.STRING_UTF8, Note::reason,
            ByteBufCodecs.STRING_UTF8, Note::shop,
            Want.STREAM_CODEC.apply(ByteBufCodecs.list()), Note::wants,
            ByteBufCodecs.VAR_LONG, Note::pay,
            ByteBufCodecs.STRING_UTF8, Note::filledBy,
            Note::new
        );
    }

    // this player: orders filled this batch and the most they may, all told, the gold earned, who they've helped most,
    // and their place on the standings (0: not on it)
    public record Ledger(int mine, int max, int filled, long gold, String favorite, int rank) {
        static final StreamCodec<RegistryFriendlyByteBuf, Ledger> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Ledger::mine,
            ByteBufCodecs.VAR_INT, Ledger::max,
            ByteBufCodecs.VAR_INT, Ledger::filled,
            ByteBufCodecs.VAR_LONG, Ledger::gold,
            ByteBufCodecs.STRING_UTF8, Ledger::favorite,
            ByteBufCodecs.VAR_INT, Ledger::rank,
            Ledger::new
        );
    }

    // the town: orders filled all told, its Friendship level, orders to go till the next Big Order, Big Orders due in
    // the next batch, clock ticks till the next batch, and the ferry (orders/Friendsville): 0 not yet (the town isn't
    // Best Friends), 1 to Friendsville (by the mainland ferry), 2 home (they're in Friendsville)
    public record Town(int total, int level, int toBig, int bigDue, long ticksLeft, int ferry) {
        static final StreamCodec<RegistryFriendlyByteBuf, Town> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Town::total,
            ByteBufCodecs.VAR_INT, Town::level,
            ByteBufCodecs.VAR_INT, Town::toBig,
            ByteBufCodecs.VAR_INT, Town::bigDue,
            ByteBufCodecs.VAR_LONG, Town::ticksLeft,
            ByteBufCodecs.VAR_INT, Town::ferry,
            Town::new
        );
    }

    public record Row(String name, long score, long gold, boolean me) {
        static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, Row::name,
            ByteBufCodecs.VAR_LONG, Row::score,
            ByteBufCodecs.VAR_LONG, Row::gold,
            ByteBufCodecs.BOOL, Row::me,
            Row::new
        );
    }

    public static final Type<OrderBoardPacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "order_board"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OrderBoardPacket> STREAM_CODEC = StreamCodec.composite(
        Note.STREAM_CODEC.apply(ByteBufCodecs.list()), OrderBoardPacket::notes,
        Ledger.STREAM_CODEC, OrderBoardPacket::ledger,
        Town.STREAM_CODEC, OrderBoardPacket::town,
        Row.STREAM_CODEC.apply(ByteBufCodecs.list()), OrderBoardPacket::top,
        OrderBoardPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
