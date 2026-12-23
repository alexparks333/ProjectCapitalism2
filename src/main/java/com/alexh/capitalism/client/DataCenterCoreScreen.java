package com.alexh.capitalism.client;

import com.alexh.capitalism.datacenter.CoreMenu;
import com.alexh.capitalism.economy.GoldMoney;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

// A Data Center Core's screen (datacenter/CoreMenu, DataCenters.md), drawn in code like a server console: a black
// panel with a glowing cyan edge and scanlines. Top: the racks round it (a little blinking rack for each, up to 24
// shown) and what each player can keep here. Middle: YOUR gold here as a bar (here / what you can keep). Then what you
// carry and your whole E-Wallet, and two rows of buttons: DEPOSIT +1 / +10 / MAX, WITHDRAW -1 / -10 / ALL. A line at the
// bottom says you can take it out anywhere from your phone's E-Wallet.
public class DataCenterCoreScreen extends AbstractContainerScreen<CoreMenu> {

    private static final int W = 220;
    private static final int H = 188;
    private static final int CYAN = 0xFF38E0F0;
    private static final int TEXT = 0xFFDDF6FA;
    private static final int DIM = 0xFF6F9AA4;
    private static final int GOLD = 0xFFF2C94C;
    private static final int GREEN = 0xFF5CF08A;
    private static final int RED = 0xFFFF6A60;

    // the buttons: label, x, y (from the panel's corner), width, the menu button
    private record Button(String label, int x, int y, int w, int id) {
    }

    private static final List<Button> BUTTONS = List.of(
        new Button("+1", 72, 118, 40, CoreMenu.DEPOSIT_1), new Button("+10", 116, 118, 40, CoreMenu.DEPOSIT_10),
        new Button("MAX", 160, 118, 48, CoreMenu.DEPOSIT_MAX),
        new Button("-1", 72, 140, 40, CoreMenu.WITHDRAW_1), new Button("-10", 116, 140, 40, CoreMenu.WITHDRAW_10),
        new Button("ALL", 160, 140, 48, CoreMenu.WITHDRAW_ALL));

    private int ticks;

    public DataCenterCoreScreen(CoreMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.ticks++;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        int l = this.leftPos;
        int t = this.topPos;
        // a glowing cyan edge round a black console, faint scanlines
        g.fill(l - 3, t - 3, l + W + 3, t + H + 3, 0xFF010406);
        g.fill(l - 2, t - 2, l + W + 2, t + H + 2, 0xFF1C7C88);
        g.fill(l - 1, t - 1, l + W + 1, t + H + 1, CYAN);
        g.fill(l, t, l + W, t + H, 0xFF070B10);
        for (int y = t + 1; y < t + H; y += 3) g.fill(l, y, l + W, y + 1, 0x0C38E0F0);
        // header bar
        g.fill(l, t, l + W, t + 16, 0xFF0E1E28);
        g.fill(l, t + 16, l + W, t + 17, 0xFF1C7C88);
        // its name (if it has one), or DATA CENTER CORE; whoever built it gets a Name button (typing replaces the title)
        if (this.nameBox == null) {
            String head = this.named() ? this.title.getString() : "DATA CENTER CORE";
            g.centeredText(this.font, this.font.plainSubstrByWidth(head, W - 90), l + W / 2, t + 4, CYAN);
        }
        if (this.menu.canName()) {
            boolean over = this.overName(mouseX, mouseY);
            int nx = l + NAME_X, ny = t + 2;
            g.fill(nx, ny, nx + NAME_W, ny + 12, over ? 0xFFFFFFFF : 0xFF1C7C88);
            g.fill(nx + 1, ny + 1, nx + NAME_W - 1, ny + 11, over ? 0xFF1C3A44 : 0xFF0E1E28);
            g.centeredText(this.font, this.nameBox == null ? "Name" : "Save", nx + NAME_W / 2, ny + 2, TEXT);
        }

        int racks = this.menu.racks();
        int hot = this.menu.hotRacks();
        // the racks: a tiny cabinet each, its lights blinking out of step; hot ones (not cooled) flash red
        g.text(this.font, "Server Racks: " + racks, l + 10, t + 22, TEXT, false);
        if (hot > 0) {
            String warn = hot + " too hot!";
            g.text(this.font, warn, l + W - 10 - this.font.width(warn), t + 22, (this.ticks / 8) % 2 == 0 ? RED : 0xFFB03A30, false);
        }
        int shown = Math.min(racks + hot, 24);
        for (int i = 0; i < shown; i++) {
            int x = l + 10 + i * 8, y = t + 33;
            boolean cool = i < racks;
            g.fill(x, y, x + 6, y + 12, cool ? 0xFF1A1E24 : 0xFF3A1A18);
            g.fill(x + 1, y + 1, x + 5, y + 11, 0xFF0A0C10);
            for (int k = 0; k < 3; k++) {
                boolean on = ((this.ticks / 4 + i * 7 + k * 3) % 5) != 0;
                int lit = cool ? (k == 1 ? 0xFF3A9CFF : 0xFF4CF07A) : 0xFFFF4A3A;
                g.fill(x + 2, y + 2 + k * 3, x + 4, y + 3 + k * 3, on ? lit : cool ? 0xFF14301E : 0xFF301410);
            }
        }
        if (racks + hot > shown) g.text(this.font, "+" + (racks + hot - shown), l + 10 + shown * 8 + 2, t + 36, DIM, false);
        if (racks + hot == 0) {
            int size = com.alexh.capitalism.datacenter.DataCenters.areaSize();
            g.text(this.font, "No racks yet: build Server Racks", l + 10, t + 33, RED, false);
            g.text(this.font, "in the " + size + "x" + size + " round this core.", l + 10, t + 43, RED, false);
        }
        long cap = this.menu.capacity();
        // your gold here is frozen only while it's more than the cooled racks hold; with hot racks this line takes turns
        // with how to cool them
        boolean frozen = this.menu.here() > cap;
        if (frozen && (this.ticks / 60) % 2 == 0) {
            g.text(this.font, "Your gold here is FROZEN: cool more", l + 10, t + 50, RED, false);
        } else if (hot > 0 && (this.ticks / 60) % 2 == 1) {
            g.text(this.font, "Pipe hot racks to a Water Pump", l + 10, t + 50, RED, false);
        } else if (frozen) {
            g.text(this.font, "racks to hold it (it's not lost)", l + 10, t + 50, RED, false);
        } else {
            g.text(this.font, "Each player keeps up to " + GoldMoney.format(cap) + " here", l + 10, t + 50, DIM, false);
        }

        // your gold here, as a bar
        long here = this.menu.here();
        g.text(this.font, "Yours here:", l + 10, t + 64, TEXT, false);
        String amount = GoldMoney.format(here) + " / " + GoldMoney.format(cap);
        g.text(this.font, amount, l + W - 10 - this.font.width(amount), t + 64, here > cap ? RED : GOLD, false);
        int bx0 = l + 10, bx1 = l + W - 10, by = t + 75;
        g.fill(bx0, by, bx1, by + 8, 0xFF0E1E28);
        if (cap > 0) {
            int fill = (int) Math.min(bx1 - bx0 - 2, (bx1 - bx0 - 2) * here / cap);
            g.fill(bx0 + 1, by + 1, bx0 + 1 + fill, by + 7, here >= cap ? 0xFFE0B040 : GOLD);
            g.fill(bx0 + 1, by + 1, bx0 + 1 + fill, by + 2, 0x60FFFFFF);
        }
        if (here > cap) g.text(this.font, "Over the limit (racks taken away): take some out", l + 10, t + 86, RED, false);

        // what you carry, your E-Wallet
        g.item(new ItemStack(Items.GOLD_INGOT), l + 10, t + 96);
        g.text(this.font, "Carrying " + GoldMoney.format(this.menu.carried()), l + 30, t + 96, TEXT, false);
        g.text(this.font, "E-Wallet " + GoldMoney.format(this.menu.total()), l + 30, t + 106, CYAN, false);

        // the buttons
        g.text(this.font, "DEPOSIT", l + 10, t + 123, GREEN, false);
        g.text(this.font, "WITHDRAW", l + 10, t + 145, GOLD, false);
        for (Button b : BUTTONS) {
            boolean over = this.over(b, mouseX, mouseY);
            int x = l + b.x(), y = t + b.y();
            int edge = b.id() <= CoreMenu.DEPOSIT_MAX ? GREEN : GOLD;
            g.fill(x, y, x + b.w(), y + 18, over ? 0xFFFFFFFF : edge);
            g.fill(x + 1, y + 1, x + b.w() - 1, y + 17, over ? 0xFF1C3A44 : 0xFF0E1E28);
            g.centeredText(this.font, b.label(), x + b.w() / 2, y + 5, TEXT);
        }
        // the E-Wallet hint
        List<FormattedCharSequence> hint = this.font.split(Component.literal("Take it out anywhere: phone > E-Wallet, or /ewallet"), W - 20);
        int y = t + H - 3 - 10 * hint.size();
        for (FormattedCharSequence line : hint) {
            g.centeredText(this.font, line, l + W / 2, y, DIM);
            y += 10;
        }
    }

    // ── naming it (whoever built it: CoreMenu.canName; NameDataCenterPacket) ──

    private static final int NAME_W = 36, NAME_X = W - NAME_W - 4;
    private net.minecraft.client.gui.components.@org.jspecify.annotations.Nullable EditBox nameBox;

    // has it been given a name (the title isn't just "Data Center Core")?
    private boolean named() {
        return !this.title.getString().equals(Component.translatable("block.capitalism.data_center_core").getString());
    }

    private boolean overName(double mx, double my) {
        int x = this.leftPos + NAME_X, y = this.topPos + 2;
        return this.menu.canName() && mx >= x && mx < x + NAME_W && my >= y && my < y + 12;
    }

    private void startNaming() {
        this.nameBox = new net.minecraft.client.gui.components.EditBox(this.font, this.leftPos + 8, this.topPos + 2, NAME_X - 12, 12, Component.literal("Name"));
        this.nameBox.setMaxLength(com.alexh.capitalism.datacenter.DataCenters.MAX_NAME);
        this.nameBox.setValue(this.named() ? this.title.getString() : "");
        this.nameBox.setHint(Component.literal("Name this data center"));
        this.addRenderableWidget(this.nameBox);
        this.setFocused(this.nameBox);
        this.nameBox.setFocused(true);
    }

    // sends the name (the server reopens the screen with it as the title)
    private void saveName() {
        if (this.nameBox == null) return;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new com.alexh.capitalism.network.NameDataCenterPacket(this.nameBox.getValue()));
        this.removeWidget(this.nameBox);
        this.nameBox = null;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (this.nameBox != null && this.nameBox.isFocused()) {
            if (event.isConfirmation()) {
                this.saveName();
                return true;
            }
            if (event.key() == InputConstants.KEY_ESCAPE) {
                this.removeWidget(this.nameBox);
                this.nameBox = null;
                return true;
            }
            // (typing a name: E and the like don't close the screen)
            this.nameBox.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private boolean over(Button b, double mx, double my) {
        int x = this.leftPos + b.x(), y = this.topPos + b.y();
        return mx >= x && mx < x + b.w() && my >= y && my < y + 18;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int xm, int ym) {
        // (the header draws the title; no inventory here)
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && this.minecraft.gameMode != null) {
            if (this.overName(event.x(), event.y())) {
                if (this.nameBox == null) this.startNaming();
                else this.saveName();
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
            for (Button b : BUTTONS) {
                if (this.over(b, event.x(), event.y())) {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, b.id());
                    this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }
}
