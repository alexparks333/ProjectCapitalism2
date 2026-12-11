package com.alexh.capitalism.client;

import com.alexh.capitalism.cards.CardSellMenu;
import com.alexh.capitalism.economy.GoldMoney;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

// Selling cards to Shellby in bulk (cards/CardSellMenu), drawn here in his shop's white and light blue: "Back to Shop"
// and "Sell Cards" on top, three rows of sell spots, what they're worth, then your inventory. Shift-click cards in.
public class CardSellScreen extends AbstractContainerScreen<CardSellMenu> {

    private static final int PANEL = 0xFFF2F8FC;
    private static final int PANEL_EDGE = 0xFF3C8AB8;
    private static final int BAND = 0xFF8ACBEA;
    private static final int TEXT = 0xFF1E4A66;
    private static final int GOLD = 0xFFB07A10;
    private static final int SLOT_EDGE = 0xFF5A88A6;
    private static final int SLOT_LIP = 0xFFFFFFFF;
    private static final int SLOT_INSIDE = 0xFFB8D8EA;
    private static final int SPOT_INSIDE = 0xFFD6ECF6;

    private Button sell;

    public CardSellScreen(CardSellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, CardSellMenu.HEIGHT);
        this.inventoryLabelY = CardSellMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(Button.builder(Component.literal("Back to Shop"), b -> this.click(CardSellMenu.BACK))
            .bounds(this.leftPos + 8, this.topPos + 18, 76, 18).build());
        this.sell = this.addRenderableWidget(Button.builder(Component.literal("Sell Cards"), b -> this.click(CardSellMenu.SELL))
            .bounds(this.leftPos + 92, this.topPos + 18, 76, 18).build());
    }

    private void click(int id) {
        if (this.minecraft.gameMode != null) this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.sell != null) this.sell.active = this.menu.total() > 0;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int x0 = this.leftPos, y0 = this.topPos, w = this.imageWidth, h = this.imageHeight;
        g.fill(x0, y0, x0 + w, y0 + h, PANEL_EDGE);
        g.fill(x0 + 2, y0 + 2, x0 + w - 2, y0 + h - 2, PANEL);
        // a light blue band behind the title, and a thin one between the spots and your inventory
        g.fill(x0 + 2, y0 + 2, x0 + w - 2, y0 + 15, BAND);
        g.fill(x0 + 6, y0 + CardSellMenu.INV_Y - 14, x0 + w - 6, y0 + CardSellMenu.INV_Y - 13, BAND);
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot slot = this.menu.slots.get(i);
            int sx = x0 + slot.x - 1, sy = y0 + slot.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, SLOT_EDGE);
            g.fill(sx + 1, sy + 1, sx + 18, sy + 18, SLOT_LIP);
            g.fill(sx + 1, sy + 1, sx + 17, sy + 17, i < CardSellMenu.SPOTS ? SPOT_INSIDE : SLOT_INSIDE);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        g.text(this.font, this.title, (this.imageWidth - this.font.width(this.title)) / 2, 5, TEXT, false);
        g.text(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, TEXT, false);
        long total = this.menu.total();
        String worth = total > 0 ? "Total: " + GoldMoney.format(total) : "Shift-click cards in";
        g.text(this.font, worth, this.imageWidth - 8 - this.font.width(worth), this.inventoryLabelY, total > 0 ? GOLD : TEXT, false);
    }
}
