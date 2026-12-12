package com.alexh.capitalism.cards;

import net.minecraft.ChatFormatting;

// How rare a trading card is (TradingCard), each with its own colour (the card's frame, name plate and art are tinted
// with it: tools/make_cards.ps1) and its own mark in the card's footer: Common a dot, Uncommon a diamond, Rare a star,
// Epic a gold star, Secret Rare a rainbow star.
public enum CardRarity {
    COMMON("Common", ChatFormatting.GRAY, 0xFFA9B0B8),
    UNCOMMON("Uncommon", ChatFormatting.GREEN, 0xFF4FB35A),
    RARE("Rare", ChatFormatting.BLUE, 0xFF3E7FD9),
    EPIC("Epic", ChatFormatting.LIGHT_PURPLE, 0xFF9A4FD6),
    // the SSPs: art cards, numbered past the set, one pack in 100 (the last card), never played (TradingCard.isArt)
    SECRET("Secret Rare", ChatFormatting.YELLOW, 0xFFFF70C8);

    public final String title;
    public final ChatFormatting color;
    // its colour on screen (the glow round it when it's revealed)
    public final int argb;

    CardRarity(String title, ChatFormatting color, int argb) {
        this.title = title;
        this.color = color;
        this.argb = argb;
    }
}
