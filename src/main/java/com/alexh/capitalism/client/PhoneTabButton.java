package com.alexh.capitalism.client;

import com.alexh.capitalism.phone.Phone;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

// The "Phone" tab on the left of the survival inventory, right under the Wellness tab (Phone.md). A little drawn phone;
// a red badge with the unread texts, and it flashes green while a call is ringing in.
public class PhoneTabButton extends AbstractButton {

    private static final int SIZE = 24;
    private static final int GAP = 26;

    private final AbstractContainerScreen<?> screen;

    public PhoneTabButton(AbstractContainerScreen<?> screen) {
        super(screen.getLeftPos() - SIZE + 2, screen.getTopPos() + 8 + GAP, SIZE, SIZE, Component.literal("Phone"));
        this.screen = screen;
        this.setTooltip(Tooltip.create(Component.literal("Phone")));
    }

    @Override
    public void onPress(InputWithModifiers input) {
        PhoneScreen.open(true);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        // stay attached to the inventory's left edge, under the Wellness tab
        this.setX(this.screen.getLeftPos() - SIZE + 2);
        this.setY(this.screen.getTopPos() + 8 + GAP);

        int x = this.getX();
        int y = this.getY();
        boolean hovered = this.isHoveredOrFocused();
        boolean ringing = ClientPhoneData.callState == Phone.RINGING && (System.currentTimeMillis() / 400) % 2 == 0;
        graphics.fill(x, y, x + SIZE, y + SIZE, 0xFF000000);
        graphics.fill(x + 1, y + 1, x + SIZE, y + SIZE - 1, ringing ? 0xFF7CE08A : hovered ? 0xFFE0E0E0 : 0xFFC6C6C6);
        graphics.fill(x + 1, y + 1, x + SIZE, y + 2, 0xFFFFFFFF);
        graphics.fill(x + 1, y + 1, x + 2, y + SIZE - 1, 0xFFFFFFFF);
        icon(graphics, x + 7, y + 4);

        int unread = ClientPhoneData.unreadTotal();
        if (unread > 0) {
            String n = unread > 9 ? "9+" : String.valueOf(unread);
            var font = Minecraft.getInstance().font;
            int w = Math.max(9, font.width(n) + 3);
            int bx = x + SIZE - w + 2;
            int by = y - 2;
            graphics.fill(bx, by, bx + w, by + 9, 0xFFD8312B);
            graphics.text(font, n, bx + (w - font.width(n)) / 2 + 1, by + 1, 0xFFFFFFFF, false);
        }
    }

    // a 10x16 phone: dark body, lit screen, speaker slit and home button
    static void icon(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x + 1, y, x + 9, y + 16, 0xFF1C1E24);
        graphics.fill(x, y + 1, x + 10, y + 15, 0xFF1C1E24);
        graphics.fill(x + 1, y + 2, x + 9, y + 12, 0xFF4FB8F0);
        graphics.fill(x + 2, y + 3, x + 5, y + 4, 0xFFBFE9FF);
        graphics.fill(x + 3, y + 1, x + 7, y + 2, 0xFF55585F);
        graphics.fill(x + 4, y + 13, x + 6, y + 14, 0xFF8A8D94);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
