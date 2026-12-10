package com.alexh.capitalism.cases;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;
import java.util.function.Supplier;

// Grandpa Phoenix's keys (Cases.md, cases/Crates).
public final class CaseItems {

    private CaseItems() {
    }

    // A crate key: opens one crate of its kind (used up). Only Grandpa Phoenix cuts them (a few drop around the world).
    public static class Key extends Item {
        private final Supplier<Crates.Kind> kind;

        public Key(Supplier<Crates.Kind> kind, Properties properties) {
            super(properties);
            this.kind = kind;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            Crates.Kind k = this.kind.get();
            builder.accept(Component.literal("\"Every crate's got a winner in it, kid.\"").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Opens one " + k.label + " (in the Terrorist Room)").withStyle(ChatFormatting.GOLD));
        }
    }

    // The Terrorist Room Key: opens his Terrorist Room Door (and lets you use the crates inside). Never used up.
    public static class RoomKey extends Item {

        public RoomKey(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder, TooltipFlag flag) {
            builder.accept(Component.literal("\"You're one of us now, kid.\"")
                .withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY));
            builder.accept(Component.literal("Opens the Terrorist Room Door; keep it on you").withStyle(ChatFormatting.GOLD));
        }
    }
}
