package com.alexh.capitalism.client;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.weaponsmith.SmithCraftingMenu;
import com.alexh.capitalism.weaponsmith.SmithTableBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

// A smith's crafting table (SmithCraftingMenu): the smith tables' dark molten forge (tools/make_smith_crafting_gui.ps1)
// with a 3x3 grid, a forged arrow, a big result well, a fuel slot under it and a tall lava column on the right that
// embers rise off. The faded emblem of the smith's gear sits behind the grid. The arrow glows when the grid makes
// something; for the smith's own cheap gear the result well glows too and the lava it burns shows under the arrow
// ("Needs Lava" in red when the tank's too low).
public class SmithCraftingScreen extends AbstractContainerScreen<SmithCraftingMenu> {

    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Capitalism.MODID, "textures/gui/container/smith_crafting_table.png");
    private static final int TITLE_COLOR = 0xFFF2D9B8;
    private static final int LABEL_COLOR = 0xFFD8C0A0;
    private static final int EMBER = 0xFFFF8A2A;
    private static final int EMBER_LIGHT = 0xFFFFC870;
    private static final int NEEDS_LAVA = 0xFFFF5A3A;
    // the forged arrow (texture 90,35, 24x16)
    private static final int ARROW_X = 90, ARROW_Y = 35;
    // the result well (texture 119,30 to 145,56)
    private static final int WELL_X0 = 119, WELL_Y0 = 30, WELL_X1 = 145, WELL_Y1 = 56;
    // the lava column (texture 154,18 to 161,73), filled from the bottom
    private static final int COL_X = 154, COL_Y = 18, COL_W = 8, COL_H = 56;
    private static final int COL_EMPTY = 0xFF140D0F;
    // the faded emblem (16 px item, 3x) behind the grid and arrow
    private static final int EMBLEM_X = 58, EMBLEM_Y = 17, EMBLEM_SCALE = 3, EMBLEM = 0x14E0D8D8;

    public SmithCraftingScreen(SmithCraftingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = (this.imageWidth - this.font.width(this.title)) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractBackground(graphics, mouseX, mouseY, a);
        int xo = this.leftPos, yo = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, xo, yo, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        this.drawEmblem(graphics, xo, yo);
        long now = Util.getMillis();

        // the lava column: drained from the top, a bright skin on the surface, embers off it
        int lava = this.menu.lava();
        int filled = Math.round((float) COL_H * lava / SmithTableBlockEntity.CAPACITY);
        if (filled < COL_H) graphics.fill(xo + COL_X, yo + COL_Y, xo + COL_X + COL_W, yo + COL_Y + COL_H - filled, COL_EMPTY);
        if (filled > 0) {
            int top = yo + COL_Y + COL_H - filled;
            float pulse = 0.5F + 0.5F * (float) Math.sin(now / 260.0);
            graphics.fill(xo + COL_X, top, xo + COL_X + COL_W, top + 1, ((int) (160 + 95 * pulse) << 24) | 0xFFE6A0);
            for (int i = 0; i < 5; i++) {
                long period = 1300 + i * 410L;
                float rise = ((now + i * 733L) % period) / (float) period;
                int ex = xo + COL_X + (i * 3 + 1) % COL_W;
                int ey = top - 1 - Math.round(rise * 14);
                if (ey < yo + 6) continue;
                int alpha = Math.round(230 * (1 - rise));
                graphics.fill(ex, ey, ex + 1, ey + 1, (alpha << 24) | (rise < 0.4F ? 0xFFC060 : 0xFF7A28));
            }
        }

        // the arrow: lit when the grid makes something, the light sweeping along it
        boolean result = this.menu.getSlot(SmithCraftingMenu.RESULT).hasItem();
        int cost = this.menu.resultLava();
        if (result || this.menu.needsLava()) {
            int sweep = (int) (now / 45 % 40) - 8;
            int base = this.menu.needsLava() ? NEEDS_LAVA : EMBER;
            for (int r = 0; r < 16; r++) {
                int end = 23 - (int) Math.ceil(Math.abs(r - 7.5));
                int start = r >= 5 && r <= 10 ? 0 : 15;
                for (int c = start + 1; c < end; c++) {
                    int color = Math.abs(c - sweep) <= 2 && !this.menu.needsLava() ? EMBER_LIGHT : base;
                    graphics.fill(xo + ARROW_X + c, yo + ARROW_Y + r, xo + ARROW_X + c + 1, yo + ARROW_Y + r + 1, color);
                }
            }
        }
        // the smith's own gear: the result well breathes ember light, sparks jump off it
        if (result && cost > 0) {
            float pulse = 0.5F + 0.5F * (float) Math.sin(now / 200.0);
            int glow = ((int) (70 + 110 * pulse) << 24) | 0xFF8A2A;
            graphics.fill(xo + WELL_X0 - 1, yo + WELL_Y0 - 1, xo + WELL_X1 + 2, yo + WELL_Y0, glow);
            graphics.fill(xo + WELL_X0 - 1, yo + WELL_Y1 + 1, xo + WELL_X1 + 2, yo + WELL_Y1 + 2, glow);
            graphics.fill(xo + WELL_X0 - 1, yo + WELL_Y0, xo + WELL_X0, yo + WELL_Y1 + 1, glow);
            graphics.fill(xo + WELL_X1 + 1, yo + WELL_Y0, xo + WELL_X1 + 2, yo + WELL_Y1 + 1, glow);
            for (int i = 0; i < 6; i++) {
                long period = 700 + i * 170L;
                float t = ((now + i * 391L) % period) / (float) period;
                double angle = i * 1.047 + (now / 1500.0);
                int sx = xo + (WELL_X0 + WELL_X1) / 2 + (int) Math.round(Math.cos(angle) * (13 + 6 * t));
                int sy = yo + (WELL_Y0 + WELL_Y1) / 2 + (int) Math.round(Math.sin(angle) * (13 + 6 * t)) - Math.round(4 * t);
                graphics.fill(sx, sy, sx + 1, sy + 1, (Math.round(220 * (1 - t)) << 24) | 0xFFC060);
            }
        }

        // tooltips: the column, the empty fuel slot
        if (mouseX >= xo + COL_X && mouseX < xo + COL_X + COL_W && mouseY >= yo + COL_Y && mouseY < yo + COL_Y + COL_H) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                Component.literal("Lava: " + buckets(lava) + " / " + buckets(SmithTableBlockEntity.CAPACITY) + " buckets"),
                Component.literal("Your cheap iron gear burns " + buckets(SmithCraftingMenu.IRON_LAVA) + ", diamond " + buckets(SmithCraftingMenu.DIAMOND_LAVA)).withStyle(ChatFormatting.GRAY),
                Component.literal("Lava Bucket = 1, Refined Bucket of Lava = 2").withStyle(ChatFormatting.DARK_GRAY)), mouseX, mouseY, ItemStack.EMPTY);
        }
        Slot fuel = this.menu.getSlot(SmithCraftingMenu.FUEL);
        if (!fuel.hasItem() && this.menu.getCarried().isEmpty() && mouseX >= xo + fuel.x - 1 && mouseX < xo + fuel.x + 17
            && mouseY >= yo + fuel.y - 1 && mouseY < yo + fuel.y + 17) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Fuel: Lava Bucket or Refined Bucket of Lava")), mouseX, mouseY, ItemStack.EMPTY);
        }
    }

    // the smith's gear, faded, behind the grid and the arrow (skipping the slot wells and the arrow, so it sits behind them)
    private void drawEmblem(GuiGraphicsExtractor graphics, int xo, int yo) {
        Item emblem = switch (this.menu.kind) {
            case WEAPONSMITH -> Items.IRON_SWORD;
            case TOOLSMITH -> Items.IRON_PICKAXE;
            case ARMORSMITH -> Items.IRON_HELMET;
        };
        for (int[] pixel : ItemSilhouette.pixels(emblem)) {
            for (int dy = 0; dy < EMBLEM_SCALE; dy++) {
                for (int dx = 0; dx < EMBLEM_SCALE; dx++) {
                    int x = EMBLEM_X + pixel[0] * EMBLEM_SCALE + dx, y = EMBLEM_Y + pixel[1] * EMBLEM_SCALE + dy;
                    if (inFront(x, y)) continue;
                    graphics.fill(xo + x, yo + y, xo + x + 1, yo + y + 1, EMBLEM);
                }
            }
        }
    }

    private static boolean inFront(int x, int y) {
        if (x >= 29 && x <= 82 && y >= 16 && y <= 69) return true;               // the grid
        if (x >= ARROW_X && x <= ARROW_X + 23 && y >= ARROW_Y && y <= ARROW_Y + 15) return true;
        return x >= WELL_X0 - 1 && y >= WELL_Y0 - 1 && x <= WELL_X1 + 1 && y <= WELL_Y1 + 1;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, TITLE_COLOR, false);
        graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, LABEL_COLOR, false);
        // under the arrow: the lava the smith's gear burns, or that the tank is too low
        String line = this.menu.needsLava() ? "Needs Lava" : this.menu.getSlot(SmithCraftingMenu.RESULT).hasItem() && this.menu.resultLava() > 0
            ? buckets(this.menu.resultLava()) + " lava" : null;
        if (line != null) {
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(ARROW_X + 12, ARROW_Y + 19);
            pose.scale(0.75F, 0.75F);
            graphics.text(this.font, line, -this.font.width(line) / 2, 0, this.menu.needsLava() ? NEEDS_LAVA : EMBER_LIGHT, true);
            pose.popMatrix();
        }
    }

    // 200 -> "0.2"
    private static String buckets(int millibuckets) {
        float b = millibuckets / (float) SmithTableBlockEntity.BUCKET;
        return b == Math.floor(b) ? String.valueOf((int) b) : String.format(java.util.Locale.ROOT, "%.2f", b).replaceAll("0+$", "");
    }
}
