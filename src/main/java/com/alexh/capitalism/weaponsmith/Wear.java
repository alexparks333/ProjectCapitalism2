package com.alexh.capitalism.weaponsmith;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.CapitalismConfig;
import com.alexh.capitalism.core.ModComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.List;

// Wear, like a sword's edge (Sharpness), for pickaxes and armor:
//  - Pickaxes, shovels and axes: every block mined with one (when it's the right tool) counts (PICKAXE_WEAR); obsidian counts obsidianWear (100). After
//    pickaxeMax (pickaxeBlocksBeforeDull for iron, 450; x toolWear<Material> for the rest) it's DULL: dullToolSpeed (half) its own mining speed (ToolForging.onBreakSpeed; the Efficiency enchantment still adds in
//    full) until it's sharpened at a Tool Whetstone (Toolsmiths make them).
//  - Armor: every hit the wearer takes that armor would block counts, on every armor piece worn (ARMOR_DENTS). After
//    armorMax (armorHitsBeforeDented for iron, 90; x armorWear<Material> for the rest) the piece is DENTED: dentedArmorShare (half) its armor and toughness until it's fixed at an Armor
//    Whetstone (Armorsmiths make them).
// Creative players don't wear anything down.
@EventBusSubscriber(modid = Capitalism.MODID)
public final class Wear {

    private static final List<EquipmentSlot> ARMOR_SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);

    private Wear() {
    }

    // "half" for 0.5, else "25%" (the dull / dented settings, in messages and tooltips)
    public static String share(double share) {
        return Math.abs(share - 0.5) < 1e-9 ? "half" : Math.round(share * 100) + "%";
    }

    public static String dullDamage() {
        return share(CapitalismConfig.get(CapitalismConfig.DULL_DAMAGE_MULTIPLIER));
    }

    public static String dullSpeed() {
        return share(CapitalismConfig.get(CapitalismConfig.DULL_TOOL_SPEED));
    }

    public static String dentedProtection() {
        return share(CapitalismConfig.get(CapitalismConfig.DENTED_ARMOR_SHARE));
    }

    // ── Pickaxes ──

    public static boolean isPickaxe(ItemStack stack) {
        return stack.is(ItemTags.PICKAXES);
    }

    // An iron pickaxe's edge (the config); other materials get more or less (tier())
    private static int ironPickaxeMax() {
        try {
            return CapitalismConfig.PICKAXE_BLOCKS_BEFORE_DULL.get();
        } catch (IllegalStateException notLoaded) {
            return 450;
        }
    }

    // Blocks this tool mines before it goes dull: wood 113, gold 158, stone 225, copper 270, iron 450, diamond 675,
    // netherite 900 (with the default config)
    public static int pickaxeMax(ItemStack stack) {
        return Math.max(1, Math.round(ironPickaxeMax() * tier(stack)));
    }

    public static int pickaxeUsed(ItemStack stack) {
        return stack.getOrDefault(ModComponents.PICKAXE_WEAR.get(), 0);
    }

    public static int pickaxeLeft(ItemStack stack) {
        return Math.max(0, pickaxeMax(stack) - pickaxeUsed(stack));
    }

    // Pickaxes, shovels and axes all wear down the same way (the "pickaxe" counter and limits are shared)
    public static boolean wears(ItemStack stack) {
        return ToolForging.isTool(stack);
    }

    public static boolean isDullTool(ItemStack stack) {
        return wears(stack) && pickaxeLeft(stack) <= 0;
    }

    // ── Armor ──

    public static boolean isArmor(ItemStack stack) {
        return stack.is(ItemTags.HEAD_ARMOR) || stack.is(ItemTags.CHEST_ARMOR) || stack.is(ItemTags.LEG_ARMOR) || stack.is(ItemTags.FOOT_ARMOR);
    }

    // An iron armor piece's condition (the config); other materials get more or less (tier())
    private static int ironArmorMax() {
        try {
            return CapitalismConfig.ARMOR_HITS_BEFORE_DENTED.get();
        } catch (IllegalStateException notLoaded) {
            return 90;
        }
    }

    // Hits this piece takes before it's dented: leather 45, gold 54, chainmail / copper 68, iron 90, diamond 135,
    // netherite 180 (with the default config)
    public static int armorMax(ItemStack stack) {
        return Math.max(1, Math.round(ironArmorMax() * tier(stack)));
    }

    // How long a material lasts compared to iron, from the item's name (iron_pickaxe, diamond_helmet...): the server
    // settings toolWear* and armorWear* (CapitalismConfig, weaponsmith.*)
    public static float tier(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        boolean armor = isArmor(stack);
        ModConfigSpec.DoubleValue setting;
        if (path.startsWith("netherite_")) setting = armor ? CapitalismConfig.ARMOR_WEAR_NETHERITE : CapitalismConfig.TOOL_WEAR_NETHERITE;
        else if (path.startsWith("diamond_")) setting = armor ? CapitalismConfig.ARMOR_WEAR_DIAMOND : CapitalismConfig.TOOL_WEAR_DIAMOND;
        else if (path.startsWith("turtle_")) setting = CapitalismConfig.ARMOR_WEAR_TURTLE;
        else if (path.startsWith("copper_")) setting = armor ? CapitalismConfig.ARMOR_WEAR_COPPER : CapitalismConfig.TOOL_WEAR_COPPER;
        else if (path.startsWith("chainmail_")) setting = CapitalismConfig.ARMOR_WEAR_CHAINMAIL;
        else if (path.startsWith("stone_")) setting = CapitalismConfig.TOOL_WEAR_STONE;
        else if (path.startsWith("golden_")) setting = armor ? CapitalismConfig.ARMOR_WEAR_GOLD : CapitalismConfig.TOOL_WEAR_GOLD;
        else if (path.startsWith("leather_")) setting = CapitalismConfig.ARMOR_WEAR_LEATHER;
        else if (path.startsWith("wooden_")) setting = CapitalismConfig.TOOL_WEAR_WOOD;
        else setting = null; // iron, and anything else: the iron figure itself
        return setting == null ? 1.0F : (float) CapitalismConfig.get(setting);
    }

    // How much of the edge a block uses (Smiths.md > Wear): obsidian obsidianWear (100); plain stone stoneWear (2) and
    // deepslate deepslateWear (3), so strip-mining dulls a pickaxe faster; ores, netherrack (mined so much) and everything else 1
    public static int wearFor(BlockState state) {
        if (state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN)) return CapitalismConfig.get(CapitalismConfig.OBSIDIAN_WEAR);
        if (state.is(Blocks.DEEPSLATE) || state.is(Blocks.COBBLED_DEEPSLATE)) return CapitalismConfig.get(CapitalismConfig.DEEPSLATE_WEAR);
        if (isPlainStone(state)) return CapitalismConfig.get(CapitalismConfig.STONE_WEAR);
        return 1;
    }

    private static boolean isPlainStone(BlockState state) {
        return state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE)
            || state.is(Blocks.COBBLESTONE) || state.is(Blocks.MOSSY_COBBLESTONE) || state.is(Blocks.END_STONE)
            || state.is(Blocks.CALCITE) || state.is(Blocks.DRIPSTONE_BLOCK) || state.is(Blocks.SMOOTH_BASALT);
    }

    public static int armorDents(ItemStack stack) {
        return stack.getOrDefault(ModComponents.ARMOR_DENTS.get(), 0);
    }

    public static int armorLeft(ItemStack stack) {
        return Math.max(0, armorMax(stack) - armorDents(stack));
    }

    public static boolean isDented(ItemStack stack) {
        return isArmor(stack) && armorLeft(stack) <= 0;
    }

    // A Tool / Armor Whetstone: like new again
    public static void restore(ItemStack stack) {
        stack.remove(ModComponents.PICKAXE_WEAR.get());
        stack.remove(ModComponents.ARMOR_DENTS.get());
    }

    // Tempered (an Ironworker's Stew): half of the wear never happens (each bit of wear has a 50% chance to be skipped)
    public static boolean tempered(net.minecraft.world.entity.player.Player player) {
        return player.hasEffect(com.alexh.capitalism.core.ModEffects.TEMPERED) && player.getRandom().nextBoolean();
    }

    // A block mined with the right tool (pickaxe, shovel or axe): one closer to dull
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BreakBlockEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player) || player.isCreative()) return;
        ItemStack pickaxe = player.getMainHandItem();
        if (!wears(pickaxe) || isDullTool(pickaxe) || pickaxe.getDestroySpeed(event.getState()) <= 1.0F) return;
        // Tempered (an Ironworker's Stew): wears half as fast
        if (tempered(player)) return;
        int used = Math.min(pickaxeMax(pickaxe), pickaxeUsed(pickaxe) + wearFor(event.getState()));
        pickaxe.set(ModComponents.PICKAXE_WEAR.get(), used);
        if (used >= pickaxeMax(pickaxe)) {
            // a short note above the hotbar, not chat
            player.sendOverlayMessage(pickaxe.getHoverName().copy().append(" went dull: sharpen it at a Tool Whetstone").withStyle(ChatFormatting.GRAY));
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 0.5F, 0.6F);
        }
    }

    // does this kind of damage dent armor (a blow, an arrow, a bite, a blast: not burning, not prickles)
    static boolean dents(net.minecraft.world.damagesource.DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_ARMOR) || source.is(DamageTypeTags.IS_FIRE)) return false;
        return !source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS) && !source.is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH)
            && !source.is(net.minecraft.world.damagesource.DamageTypes.HOT_FLOOR);
    }

    // A real hit the armor took (it landed: after the hurt cooldown and any shield): every worn piece takes a dent. Fire,
    // lava, hot floors, cactus and berry bushes never dent it (they try to hurt you every tick)
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative() || event.getInflictedDamage() <= 0) return;
        if (!dents(event.getSource())) return;
        java.util.List<String> dented = new java.util.ArrayList<>();
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack piece = player.getItemBySlot(slot);
            if (!isArmor(piece) || isDented(piece)) continue;
            if (tempered(player)) continue;
            int dents = armorDents(piece) + 1;
            piece.set(ModComponents.ARMOR_DENTS.get(), dents);
            if (dents >= armorMax(piece)) dented.add(piece.getHoverName().getString());
        }
        // every piece dented by this hit, in one short note above the hotbar (not chat)
        if (!dented.isEmpty()) {
            player.sendOverlayMessage(Component.literal("Dented: " + String.join(", ", dented) + " (fix at an Armor Whetstone)").withStyle(ChatFormatting.GRAY));
            player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.7F, 0.5F);
        }
    }

    // A dented piece: half its armor and toughness (recomputed whenever the piece changes)
    @SubscribeEvent
    public static void onItemAttributes(ItemAttributeModifierEvent event) {
        ItemStack piece = event.getItemStack();
        if (!isDented(piece)) return;
        for (ItemAttributeModifiers.Entry entry : List.copyOf(event.getModifiers())) {
            Holder<Attribute> attribute = entry.attribute();
            if (!attribute.is(Attributes.ARMOR) && !attribute.is(Attributes.ARMOR_TOUGHNESS)) continue;
            AttributeModifier modifier = entry.modifier();
            if (modifier.operation() != AttributeModifier.Operation.ADD_VALUE) continue;
            event.replaceModifier(attribute, new AttributeModifier(modifier.id(), modifier.amount() * CapitalismConfig.get(CapitalismConfig.DENTED_ARMOR_SHARE),
                modifier.operation()), entry.slot());
        }
    }
}
