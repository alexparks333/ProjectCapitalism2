package com.alexh.capitalism.friendsville;

import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.npc.JobNpc;
import com.alexh.capitalism.npc.NpcShopMenu;
import com.alexh.capitalism.npc.NpcShops;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.occupation.JobEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

// The people of Friendsville (Friendsville.md > The people): villager-looking NPCs (JobNpc: can't be hurt, moved or
// killed, never despawn) who stand at their building's "npc" mark; IslandNpcs puts them there and brings them back.
// Each has a Role: the barkeep at The Coconut Shack (sells tiki ingredients to Bartenders only), the Friendly Mart's
// clerk (fun things for Friendship Tokens: IslandMart), the Card Shop's dealer, Salty at the fisherman's hut (buys the
// island's fish: IslandFish), and three neighbours who each want something every day (IslandWishes).
public class IslandNpc extends JobNpc {

    public enum Role {
        BARKEEP("island_barkeep", "Coco", ChatFormatting.GOLD, IslandBuildings.Kind.TIKI_BAR, () -> new ItemStack(ModItems.PINA_COLADA.get())),
        CLERK("island_clerk", "Daisy", ChatFormatting.GREEN, IslandBuildings.Kind.MART, () -> new ItemStack(ModItems.FRIENDSHIP_TOKEN.get())),
        DEALER("island_dealer", "Shellby", ChatFormatting.AQUA, IslandBuildings.Kind.CARD_SHOP, () -> new ItemStack(Items.PAPER)),
        FISHER("island_fisher", "Salty", ChatFormatting.DARK_AQUA, IslandBuildings.Kind.FISH_HUT, () -> new ItemStack(Items.FISHING_ROD)),
        CORAL("island_coral", "Coral", ChatFormatting.LIGHT_PURPLE, IslandBuildings.Kind.HOUSE_CORAL, () -> new ItemStack(Items.POPPY)),
        SANDY("island_sandy", "Sandy", ChatFormatting.YELLOW, IslandBuildings.Kind.HOUSE_SANDY, () -> new ItemStack(Items.BOOK)),
        MARLIN("island_marlin", "Old Marlin", ChatFormatting.BLUE, IslandBuildings.Kind.HOUSE_MARLIN, () -> new ItemStack(Items.COD));

        public final String id;
        public final String title;
        public final ChatFormatting color;
        public final IslandBuildings.Kind home;
        final Supplier<ItemStack> held;

        Role(String id, String title, ChatFormatting color, IslandBuildings.Kind home, Supplier<ItemStack> held) {
            this.id = id;
            this.title = title;
            this.color = color;
            this.home = home;
            this.held = held;
        }

        public boolean neighbour() {
            return this == CORAL || this == SANDY || this == MARLIN;
        }

        public static @Nullable Role byId(String id) {
            for (Role r : values()) if (r.id.equals(id)) return r;
            return null;
        }
    }

    private static final EntityDataAccessor<String> ROLE = SynchedEntityData.defineId(IslandNpc.class, EntityDataSerializers.STRING);

    public IslandNpc(EntityType<? extends JobNpc> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, "");
    }

    public @Nullable Role role() {
        return Role.byId(this.entityData.get(ROLE));
    }

    public void setRole(Role role) {
        this.entityData.set(ROLE, role.id);
        this.setCustomName(Component.literal(role.title).withStyle(role.color));
        this.setCustomNameVisible(true);
        this.setItemSlot(EquipmentSlot.MAINHAND, role.held.get());
        this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override
    public String skin() {
        Role role = this.role();
        return role == null ? "" : role.id;
    }

    @Override
    public boolean stillWanted() {
        return IslandNpcs.wanted(this);
    }

    public void say(ServerPlayer player, String text) {
        Role role = this.role();
        player.sendSystemMessage(Component.literal("[" + (role == null ? "?" : role.title) + "] ").withStyle(role == null ? ChatFormatting.WHITE : role.color)
            .append(Component.literal(text).withStyle(ChatFormatting.WHITE)));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp) || hand != InteractionHand.MAIN_HAND) return InteractionResult.SUCCESS;
        Role role = this.role();
        if (role == null) return InteractionResult.SUCCESS;
        switch (role) {
            case BARKEEP -> {
                if (!sp.isCreative() && !JobEvents.has(sp, Job.BARTENDER)) {
                    this.say(sp, "Sorry, hon: the good stuff's for Bartenders only. Bring one by and they'll mix you something with pineapple in it!");
                    break;
                }
                IslandNpc self = this;
                sp.openMenu(new SimpleMenuProvider((id, inv, who) -> new NpcShopMenu(id, inv, NpcShops.ISLAND_BAR, self),
                    Component.literal("The Coconut Shack")), buf -> buf.writeUtf(NpcShops.ISLAND_BAR));
            }
            case CLERK -> IslandMart.open(sp);
            case DEALER -> {
                // holding cards: he buys them back (cards/CardSellBack)
                if (com.alexh.capitalism.cards.CardSellBack.talk(sp, this)) break;
                IslandNpc self = this;
                sp.openMenu(new SimpleMenuProvider((id, inv, who) -> new NpcShopMenu(id, inv, NpcShops.ISLAND_CARDS, self),
                    Component.literal("Shellby's Card Shop")), buf -> buf.writeUtf(NpcShops.ISLAND_CARDS));
            }
            case FISHER -> IslandFish.talk(sp, this);
            default -> IslandWishes.talk(sp, this, role, sp.isShiftKeyDown());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("role", this.entityData.get(ROLE));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        Role role = Role.byId(input.getStringOr("role", ""));
        if (role != null) this.setRole(role);
    }
}
