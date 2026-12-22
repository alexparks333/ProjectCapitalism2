package com.alexh.capitalism.cards;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.ChatFormatting;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

// A numbered card's serial (Friendsville.md > Numbered cards): its tier (out of 25, 10, 5 or 1) and its number in it,
// "4/25". Kept on the card's item (core/ModComponents.CARD_SERIAL), so a numbered card never stacks with anything.
// Which serials are out is the server's SerialPool.
public record Serial(int tier, int number) {

    // the tiers, rarest last, and the odds an Epic pull rolls each (the rest: not numbered)
    public static final int[] TIERS = {25, 10, 5, 1};
    public static final float[] ODDS = {0.08F, 0.04F, 0.02F, 0.005F};

    public static final Codec<Serial> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("tier").forGetter(Serial::tier),
        Codec.INT.fieldOf("number").forGetter(Serial::number)
    ).apply(i, Serial::new));
    public static final StreamCodec<ByteBuf, Serial> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, Serial::tier,
        ByteBufCodecs.VAR_INT, Serial::number,
        Serial::new
    );

    public String label() {
        return this.number + "/" + this.tier;
    }

    // its tier's name: Silver /25, Diamond /10, Molten /5, Gold /1
    public static String name(int tier) {
        return switch (tier) {
            case 25 -> "Silver";
            case 10 -> "Diamond";
            case 5 -> "Molten";
            case 1 -> "Gold";
            default -> "";
        };
    }

    public String name() {
        return name(this.tier);
    }

    public static int color(int tier) {
        return switch (tier) {
            case 25 -> 0xFFDDE2EA;
            case 10 -> 0xFF7FE8FF;
            case 5 -> 0xFFFF7A20;
            case 1 -> 0xFFFFD860;
            default -> 0xFFFFFFFF;
        };
    }

    public int color() {
        return color(this.tier);
    }

    public ChatFormatting chat() {
        return switch (this.tier) {
            case 25 -> ChatFormatting.WHITE;
            case 10 -> ChatFormatting.AQUA;
            case 5 -> ChatFormatting.RED;
            default -> ChatFormatting.GOLD;
        };
    }

    // what Shellby pays for one (nuggets; 9 a gold): an Epic /25 175 gold, /10 300, /5 550, 1/1 1,000; a Secret Rare
    // /25 400, /10 700, /5 1,500, 1/1 3,000
    public int sellPrice(CardRarity rarity) {
        if (rarity == CardRarity.ULTRA) return switch (this.tier) {
            case 25 -> 2000;
            case 10 -> 3000;
            case 5 -> 5000;
            default -> 10000;
        } * 9;
        int gold = rarity == CardRarity.SECRET ? switch (this.tier) {
            case 25 -> 400;
            case 10 -> 700;
            case 5 -> 1500;
            default -> 3000;
        } : switch (this.tier) {
            case 25 -> 175;
            case 10 -> 300;
            case 5 -> 550;
            default -> 1000;
        };
        return gold * 9;
    }

    // packed in one int (for packets): tier * 1000 + number; 0 = not numbered
    public int pack() {
        return this.tier * 1000 + this.number;
    }

    public static Serial unpack(int packed) {
        return packed <= 0 ? null : new Serial(packed / 1000, packed % 1000);
    }
}
