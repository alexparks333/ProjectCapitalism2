package com.alexh.capitalism.network;

import com.alexh.capitalism.Capitalism;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

// Server -> client: what just happened at the card table (cards/CardGame), as steps the screen plays one after another
// (client/CardGameScreen). Each step is the whole table as it is AFTER it, from the player's side (side 0 = you,
// 1 = Shellby), and what happened in it: an attack (who attacked), damage and healing (marks), a card played. Marks
// and the attacker point at units as they stood BEFORE the step (the step before's board).
// rival: in a Player vs Player game, the other player's name (their face is their skin); empty against an NPC
public record CardGamePacket(List<Step> steps, String rival) implements CustomPacketPayload {

    // head: the numbers
    public static final int YOU_LIFE = 0, YOU_NETHER = 1, YOU_MAX = 2, FOE_LIFE = 3, FOE_NETHER = 4, FOE_MAX = 5, YOU_DECK = 6, FOE_DECK = 7,
        FOE_HAND = 8, TURN = 9, OVER = 10, FIRST = 11, ATK_SIDE = 12, ATK_INDEX = 13, PLAYED = 14, PLAYED_SIDE = 15, COIN = 16, YOU_SLOTS = 17, FOE_SLOTS = 18,
        SRC_SIDE = 19, SRC_INDEX = 20, SRC_CARD = 21, FX = 22, TGT_SIDE = 23, TGT_INDEX = 24, FOE = 25, MAT = 26, YOU_TURNS = 27,
        PICK = 28, PICK_A = 29, PICK_B = 30, PICK_C = 31, FOE_SPELL = 32, FOE_PLAYED = 33, HEAD = 34;
    // PICK: a pick waiting (cards/CardGame.PICK_...: 1 the Lost Miner's dig, 2 the Endless Minecart, 3 a free card's
    // target); less than 0: the other player's picking. PICK_A-C: its cards (-1: none, or not yours to see).
    // FOE_SPELL: the other side's last spell (Herobrine's Shadow copies it; -1 none); FOE_PLAYED: how many cards they
    // played on their last turn (Warden's Heartbeat)
    // YOU_TURNS: how many turns you've had (this one too): how long your turn's timer is (CardGame.turnSeconds)
    // MAT: the table's mat (cards/CardTableBlock.MATS; 0 the classic one)
    // What made a step happen, for the screen to show it: SRC_SIDE/SRC_INDEX where it came from (a unit's index, -1
    // the player, -10 - spot an item, CAST a spell being cast, DECK their deck), SRC_CARD its card (-1 none), FX how it looks flying to
    // what it hits (its marks; TGT_SIDE/TGT_INDEX when it hits nothing that shows a number, like Swiftness).
    public static final int CAST = -20, DECK = -30;
    public static final int FX_NONE = 0, FX_HIT = 1, FX_ARROW = 2, FX_FIRE = 3, FX_POTION = 4, FX_HEAL = 5, FX_BUFF = 6, FX_BOOM = 7,
        FX_RAID = 8, FX_SWIFT = 9, FX_EGG = 10, FX_TRIDENT = 11, FX_FROST = 12, FX_DRAW = 13, FX_SNOW = 14, FX_FANGS = 15,
        FX_CURSE = 16, FX_POISON = 17, FX_VOID = 18, FX_FLOOD = 19, FX_BREATH = 20;
    // a unit: 5 ints (its card's ordinal, attack, hearts, most hearts, flags)
    public static final int UNIT = 5;
    public static final int READY = 1, FROZEN = 2, SMALL = 4, GUARD = 8, RANGED = 16, QUICK = 32, ASLEEP = 64, PASSIVE = 128, POISON = 256, WITHER = 512, PIERCE = 1024, SILENCED = 2048;
    // a Trapped Chest's meal: its own turns left before it's swallowed for good (1-3; 0: nothing inside), in bits 12-14
    public static final int SWALLOW_SHIFT = 12;
    // flies (the Ghast Mother): only Ranged units can attack it
    public static final int FLYING = 1 << 15;
    // items: for each side (you, then Shellby), each item spot: its card's ordinal (-1 empty), its turns left

    // over: 0 playing, 1 you won, 2 you lost, 3 a draw. marks: triples (side, unit or -1 for the player, amount:
    // less than 0 damage, more than 0 healing or a buff)
    // marks on an item spot: unit index -10 - spot, amount 0 (it broke)
    public record Step(String caption, int[] head, int[] you, int[] foe, int[] hand, int[] items, int[] marks) {
        public int get(int i) {
            return this.head[i];
        }

        public int units(int side) {
            return (side == 0 ? this.you : this.foe).length / UNIT;
        }

        public int unit(int side, int i, int field) {
            return (side == 0 ? this.you : this.foe)[i * UNIT + field];
        }

        public int item(int side, int spot) {
            return this.items[(side * 2 + spot) * 2];
        }

        public int itemTurns(int side, int spot) {
            return this.items[(side * 2 + spot) * 2 + 1];
        }
    }

    public static final Type<CardGamePacket> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Capitalism.MODID, "card_game"));
    public static final StreamCodec<ByteBuf, CardGamePacket> STREAM_CODEC = StreamCodec.of(CardGamePacket::write, CardGamePacket::read);

    private static void ints(ByteBuf buf, int[] a) {
        ByteBufCodecs.VAR_INT.encode(buf, a.length);
        for (int v : a) ByteBufCodecs.VAR_INT.encode(buf, v);
    }

    private static int[] ints(ByteBuf buf) {
        int[] a = new int[Math.min(256, ByteBufCodecs.VAR_INT.decode(buf))];
        for (int i = 0; i < a.length; i++) a[i] = ByteBufCodecs.VAR_INT.decode(buf);
        return a;
    }

    private static void write(ByteBuf buf, CardGamePacket p) {
        ByteBufCodecs.STRING_UTF8.encode(buf, p.rival);
        ByteBufCodecs.VAR_INT.encode(buf, p.steps.size());
        for (Step s : p.steps) {
            ByteBufCodecs.STRING_UTF8.encode(buf, s.caption);
            ints(buf, s.head);
            ints(buf, s.you);
            ints(buf, s.foe);
            ints(buf, s.hand);
            ints(buf, s.items);
            ints(buf, s.marks);
        }
    }

    private static CardGamePacket read(ByteBuf buf) {
        String rival = ByteBufCodecs.STRING_UTF8.decode(buf);
        int n = Math.min(400, ByteBufCodecs.VAR_INT.decode(buf));
        List<Step> steps = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            String caption = ByteBufCodecs.STRING_UTF8.decode(buf);
            int[] head = ints(buf);
            if (head.length < HEAD) head = java.util.Arrays.copyOf(head, HEAD);
            int[] you = ints(buf), foe = ints(buf), hand = ints(buf), items = ints(buf), marks = ints(buf);
            if (items.length < 8) items = new int[]{-1, 0, -1, 0, -1, 0, -1, 0};
            steps.add(new Step(caption, head, you, foe, hand, items, marks));
        }
        return new CardGamePacket(steps, rival);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
