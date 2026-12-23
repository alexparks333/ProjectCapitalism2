package com.alexh.capitalism.designer;

import com.alexh.capitalism.back.Back;
import com.alexh.capitalism.core.ModBlocks;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.gametest.GameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import java.util.List;

// Automated checks for the Designer (Designer.md), run by the game test server (gametest/GameTests,
// `gradlew runGameTestServer`): the bag slots (how many, what fits), the rule that a bag only holds things while worn
// (taking it off, swapping it, shift-clicking it or dying spills them), shift-clicking into the bag, the Sewing
// Machine (sewing in order, slips wear the needle, the thread snapping, a finished Patch) and the Designer Table.
public final class DesignerTests {

    private static final int BACK = 46;
    private static final int FIRST_BAG = 47;

    static {
        GameTests.register("designer_bag_slots", DesignerTests::bagSlots);
        GameTests.register("designer_bag_spills", DesignerTests::bagSpills);
        GameTests.register("designer_sewing_machine", DesignerTests::sewingMachine);
        GameTests.register("designer_table", DesignerTests::designerTable);
        GameTests.register("designer_mixed_bags_and_hats", DesignerTests::mixedBagsAndHats);
        GameTests.register("designer_freezer_sling", DesignerTests::freezerSling);
        GameTests.register("designer_gender_hat", DesignerTests::genderHat);
        GameTests.register("designer_rich_wife", DesignerTests::richWife);
        GameTests.register("designer_headphones", DesignerTests::headphones);
        GameTests.register("designer_stand", DesignerTests::stand);
    }

    private DesignerTests() {
    }

    // Loaded by GameTests.init (runs the static block above)
    public static void init() {
    }

    private static Slot bagSlot(ServerPlayer player, int i) {
        return player.inventoryMenu.slots.get(FIRST_BAG + i);
    }

    // Item entities lying around the player with this item
    private static int dropped(GameTests.Checks c, ServerPlayer player, Item item) {
        List<ItemEntity> items = c.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4), entity -> entity.getItem().is(item));
        int count = items.stream().mapToInt(entity -> entity.getItem().getCount()).sum();
        items.forEach(ItemEntity::discard);
        return count;
    }

    // The Utility tier: the Frozen Patch (Diamond needle, its ice seam) and the Freezer Sling (14 slots of food or meat,
    // which keeps meat like a Freezer, no fuel)
    private static void freezerSling(GameTests.Checks c) {
        c.check(Pattern.FROZEN_PATCH.tier == Pattern.Tier.UTILITY && Pattern.FROZEN_PATCH.needle() == ModItems.DIAMOND_SEWING_NEEDLE.get(),
            "the Frozen Patch is a Utility patch, sewn with a Diamond needle");
        c.check(Pattern.Tier.UTILITY.difficulty > Pattern.Tier.FANCY.difficulty && Pattern.Tier.UTILITY.difficulty < Pattern.Tier.LUXURY.difficulty,
            "Utility patches are medium-hard");
        c.check(Pattern.Style.of(Items.ICE) == Pattern.Style.ICY && Pattern.Style.of(Items.SNOWBALL) == Pattern.Style.ICY, "ice and snowballs sew an icy seam");
        c.check(Bag.FREEZER_SLING.line == Design.Line.UTILITY && Bag.FREEZER_SLING.slots == 14
            && Bag.FREEZER_SLING.patches().equals(java.util.List.of(ModItems.SILK_PATCH.get(), ModItems.FROZEN_PATCH.get(), ModItems.FROZEN_PATCH.get(), ModItems.SILK_PATCH.get())),
            "the Freezer Sling: Utility Bags, 14 slots, Silk / Frozen / Frozen / Silk");
        boolean allWearable = true;
        for (Bag bag : Bag.values()) allWearable &= new ItemStack(bag.item()).is(Back.BACK_ITEMS);
        c.check(allWearable, "every bag (the Freezer Sling too) can be worn in the Back slot");
        ServerPlayer player = c.player();
        Back.set(player, new ItemStack(ModItems.FREEZER_SLING.get()));
        ItemStack slab = com.alexh.capitalism.farmer.Freshness.newSlab(com.alexh.capitalism.farmer.MeatCut.BEEF_RIB, c.level().getGameTime(), c.level().getRandom());
        c.check(bagSlot(player, 0).mayPlace(new ItemStack(Items.BREAD)) && bagSlot(player, 0).mayPlace(slab)
            && !bagSlot(player, 0).mayPlace(new ItemStack(Items.DIRT)), "it takes food and Meat Slabs, nothing else");
        long now = c.level().getGameTime();
        slab.set(com.alexh.capitalism.core.ModComponents.ROTS_AT.get(), now + 1000);
        bagSlot(player, 0).set(slab);
        com.alexh.capitalism.farmer.FreshnessEvents.update(player);
        com.alexh.capitalism.farmer.Chill chill = bagSlot(player, 0).getItem().get(com.alexh.capitalism.core.ModComponents.CHILL.get());
        c.check(chill != null && chill.slower() == 6 && chill.leftAtNormalRate(now + 600) == 900, "meat in it keeps 6x as long (600 ticks only take 100 off)");
        Back.set(player, ItemStack.EMPTY);
        dropped(c, player, com.alexh.capitalism.farmer.MeatCut.BEEF_RIB.slab());
    }

    private static void bagSlots(GameTests.Checks c) {
        ServerPlayer player = c.player();
        c.check(player.inventoryMenu.slots.size() == FIRST_BAG + Bag.MAX_SLOTS, "the inventory has the bag slots after the Back slot");
        c.check(!bagSlot(player, 0).isActive(), "no bag: no bag slots");
        Back.set(player, new ItemStack(ModItems.BACKPACK.get()));
        c.check(bagSlot(player, 1).isActive() && !bagSlot(player, 2).isActive(), "a Backpack has 2 slots");
        c.check(bagSlot(player, 0).mayPlace(new ItemStack(Items.DIRT)), "a Backpack takes anything");
        c.check(!bagSlot(player, 0).mayPlace(new ItemStack(ModItems.FOOD_SATCHEL.get())) && !bagSlot(player, 0).mayPlace(new ItemStack(Items.SHULKER_BOX)),
            "no bags or shulker boxes in a bag");
        c.check(bagSlot(player, 0).mayPlace(new ItemStack(Items.FURNACE)) && bagSlot(player, 0).mayPlace(new ItemStack(Items.CHEST)),
            "an empty furnace or chest fits in a bag");
        ItemStack fullChest = new ItemStack(Items.CHEST);
        fullChest.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        c.check(!bagSlot(player, 0).mayPlace(fullChest), "a chest with items packed in it doesn't");
        Back.set(player, new ItemStack(ModItems.FOOD_SATCHEL.get()));
        c.check(bagSlot(player, 3).isActive() && !bagSlot(player, 4).isActive(), "a Food Satchel has 4 slots");
        c.check(bagSlot(player, 0).mayPlace(new ItemStack(Items.BREAD)) && !bagSlot(player, 0).mayPlace(new ItemStack(Items.DIRT)), "a Food Satchel only takes food");
        Back.set(player, new ItemStack(ModItems.DECK_BOX_BAG.get()));
        ItemStack someCard = new ItemStack(ModItems.CARDS.values().iterator().next().get());
        c.check(bagSlot(player, 0).mayPlace(someCard) && bagSlot(player, 0).getMaxStackSize(someCard) == 3 && bagSlot(player, 24).isActive(),
            "a Deck Box Bag takes cards, 3 of the same card a slot, in 25 slots");
        Back.set(player, new ItemStack(ModItems.FOOD_SATCHEL.get()));
        Back.set(player, new ItemStack(ModItems.SEED_SATCHEL.get()));
        c.check(bagSlot(player, 9).isActive() && !bagSlot(player, 10).isActive(), "a Seed Satchel has 10 slots");
        c.check(bagSlot(player, 0).mayPlace(new ItemStack(Items.WHEAT_SEEDS)) && bagSlot(player, 0).mayPlace(new ItemStack(ModItems.RICE_SEEDS.get()))
            && !bagSlot(player, 0).mayPlace(new ItemStack(Items.BREAD)), "a Seed Satchel only takes seeds");

        // what goes in is kept in the worn bag
        bagSlot(player, 0).set(new ItemStack(Items.WHEAT_SEEDS, 20));
        c.check(Bags.hasContents(Back.get(player)), "the seeds are kept in the worn satchel");
        // shift-clicking seeds from the inventory goes into the satchel
        player.inventoryMenu.slots.get(9).set(new ItemStack(Items.BEETROOT_SEEDS, 12));
        player.inventoryMenu.quickMoveStack(player, 9);
        c.check(player.inventoryMenu.slots.get(9).getItem().isEmpty() && bagSlot(player, 1).getItem().is(Items.BEETROOT_SEEDS),
            "shift-clicking seeds puts them in the satchel");
        Back.set(player, ItemStack.EMPTY);
        dropped(c, player, Items.WHEAT_SEEDS);
        dropped(c, player, Items.BEETROOT_SEEDS);
    }

    private static void bagSpills(GameTests.Checks c) {
        ServerPlayer player = c.player();
        // taking it out of the Back slot: the things spill, the bag comes off empty
        Back.set(player, new ItemStack(ModItems.BACKPACK.get()));
        bagSlot(player, 0).set(new ItemStack(Items.DIAMOND, 3));
        ItemStack taken = player.inventoryMenu.slots.get(BACK).remove(1);
        c.check(taken.is(ModItems.BACKPACK.get()) && !taken.has(DataComponents.CONTAINER), "taken off, the Backpack is empty");
        c.check(dropped(c, player, Items.DIAMOND) == 3, "what was in it drops on the ground");

        // swapping it for another bag spills the first one
        Back.set(player, new ItemStack(ModItems.BACKPACK.get()));
        bagSlot(player, 1).set(new ItemStack(Items.EMERALD, 5));
        ItemStack old = Back.get(player);
        Back.set(player, new ItemStack(ModItems.FOOD_SATCHEL.get()));
        c.check(!old.has(DataComponents.CONTAINER) && dropped(c, player, Items.EMERALD) == 5, "swapping bags spills the old one");
        c.check(bagSlot(player, 1).getItem().isEmpty(), "the new bag starts empty");

        // shift-clicking it off your back
        Back.set(player, new ItemStack(ModItems.BACKPACK.get()));
        bagSlot(player, 0).set(new ItemStack(Items.GOLD_INGOT, 2));
        player.inventoryMenu.quickMoveStack(player, BACK);
        boolean emptyInInventory = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(ModItems.BACKPACK.get())) emptyInInventory = !stack.has(DataComponents.CONTAINER);
        }
        c.check(emptyInInventory && dropped(c, player, Items.GOLD_INGOT) == 2, "shift-clicked off, it lands in the inventory empty and its things drop");

        // dying: the things drop, the bag burns (it's gone)
        player.getInventory().clearContent();
        Back.set(player, new ItemStack(ModItems.SEED_SATCHEL.get()));
        bagSlot(player, 0).set(new ItemStack(Items.MELON_SEEDS, 7));
        Back.onDeath(new LivingDeathEvent(player, player.damageSources().generic()));
        List<ItemEntity> bags = c.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4), entity -> entity.getItem().is(ModItems.SEED_SATCHEL.get()));
        c.check(dropped(c, player, Items.MELON_SEEDS) == 7, "dying drops what was in the bag");
        c.check(bags.isEmpty() && Back.get(player).isEmpty(), "and the bag itself is destroyed");
        bags.forEach(ItemEntity::discard);
    }

    private static void sewingMachine(GameTests.Checks c) {
        ServerPlayer player = c.player();
        BlockPos at = c.helper.absolutePos(new BlockPos(1, 2, 1));
        c.level().setBlockAndUpdate(at, ModBlocks.SEWING_MACHINE.get().defaultBlockState());
        SewingMachineBlockEntity machine = (SewingMachineBlockEntity) c.level().getBlockEntity(at);
        c.check(machine.problem() != null, "no pattern: nothing to sew");
        machine.choose(Pattern.LEATHER_PATCH.ordinal());
        machine.setItem(SewingMachineBlockEntity.MATERIALS, new ItemStack(Items.LEATHER, 2));
        machine.setItem(SewingMachineBlockEntity.MATERIALS + 1, new ItemStack(Items.LEATHER, 2));
        machine.setItem(SewingMachineBlockEntity.MATERIALS + 2, new ItemStack(Items.STRING));
        c.check(machine.problem() != null, "no needle: can't sew");
        machine.setItem(SewingMachineBlockEntity.NEEDLE, new ItemStack(ModItems.IRON_SEWING_NEEDLE.get(), 5));
        c.check(machine.problem() == null, "pattern, materials and Iron needles: ready");
        machine.setItem(SewingMachineBlockEntity.NEEDLE, new ItemStack(ModItems.DIAMOND_SEWING_NEEDLE.get(), 5));
        c.check(machine.problem() != null, "a Generic patch won't sew with Diamond needles");
        machine.setItem(SewingMachineBlockEntity.NEEDLE, new ItemStack(ModItems.IRON_SEWING_NEEDLE.get(), 5));

        machine.sewn(player, 0);
        c.check(machine.next() == 1 && machine.getItem(SewingMachineBlockEntity.MATERIALS).getCount() == 1, "a clean seam sews the first material on (one used)");
        machine.choose(Pattern.STRAP_PATCH.ordinal());
        c.check(machine.pattern() == Pattern.LEATHER_PATCH, "the pattern can't change half way");

        machine.sewn(player, 1);
        c.check(machine.next() == 1 && machine.getNeedles() == 4 && machine.getItem(SewingMachineBlockEntity.MATERIALS + 1).getCount() == 2,
            "a slip: one needle breaks, the material is kept and that spot isn't done");
        machine.setItem(SewingMachineBlockEntity.NEEDLE, ItemStack.EMPTY);
        c.check(machine.problem() != null, "no needles: can't sew");
        machine.setItem(SewingMachineBlockEntity.NEEDLE, new ItemStack(ModItems.IRON_SEWING_NEEDLE.get(), 2));
        machine.sewn(player, 0);
        machine.sewn(player, 0);
        ItemStack out = machine.getItem(SewingMachineBlockEntity.OUTPUT);
        c.check(out.is(ModItems.LEATHER_PATCH.get()) && machine.sewn() == 0 && machine.getNeedles() == 2, "the last material finishes the Leather Patch (a clean seam breaks none)");

        machine.setItem(SewingMachineBlockEntity.MATERIALS, new ItemStack(Items.LEATHER));
        machine.sewn(player, 0);
        machine.unpick();
        c.check(machine.sewn() == 0 && machine.next() == 0, "unpicking starts the patch again");
        machine.choose(Pattern.STRAP_PATCH.ordinal());
        c.check(machine.pattern() == Pattern.STRAP_PATCH, "then the pattern can change");
        // Fancy: any color of wool, Diamond needles; Luxury: Diamond needles
        machine.setItem(SewingMachineBlockEntity.OUTPUT, ItemStack.EMPTY);
        machine.choose(Pattern.VELVET_PATCH.ordinal());
        c.check(machine.canPlaceItem(SewingMachineBlockEntity.MATERIALS, new ItemStack(Items.WOOL.lime()))
            && machine.canPlaceItem(SewingMachineBlockEntity.MATERIALS, new ItemStack(Items.WOOL.purple())), "a Velvet Patch takes any color of wool");
        machine.setItem(SewingMachineBlockEntity.MATERIALS, new ItemStack(Items.WOOL.lime()));
        c.check(machine.problem() != null, "a Fancy patch won't sew with Iron needles");
        machine.setItem(SewingMachineBlockEntity.MATERIALS, ItemStack.EMPTY);
        machine.setItem(SewingMachineBlockEntity.OUTPUT, ItemStack.EMPTY);
        machine.choose(Pattern.GUCCI_PATCH.ordinal());
        machine.setItem(SewingMachineBlockEntity.MATERIALS, new ItemStack(Items.LEATHER));
        c.check(machine.problem() != null, "a Luxury patch won't sew with Iron needles");
        machine.setItem(SewingMachineBlockEntity.NEEDLE, new ItemStack(ModItems.DIAMOND_SEWING_NEEDLE.get()));
        c.check(machine.problem() == null, "it sews with Diamond needles");
        c.level().removeBlock(at, false);
    }

    private static void designerTable(GameTests.Checks c) {
        ServerPlayer player = c.player();
        BlockPos at = c.helper.absolutePos(new BlockPos(3, 2, 1));
        c.level().setBlockAndUpdate(at, ModBlocks.DESIGNER_TABLE.get().defaultBlockState());
        DesignerTableBlockEntity table = (DesignerTableBlockEntity) c.level().getBlockEntity(at);
        table.choose(Bag.BACKPACK.ordinal());
        table.setItem(DesignerTableBlockEntity.LEATHER, new ItemStack(Items.LEATHER, 2));
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.IRON_SEWING_NEEDLE.get(), 5));
        List<Item> patches = Bag.BACKPACK.patches();
        // the wrong patch in a slot
        table.setItem(DesignerTableBlockEntity.PATCHES, new ItemStack(ModItems.STRAP_PATCH.get()));
        for (int i = 1; i < patches.size(); i++) table.setItem(DesignerTableBlockEntity.PATCHES + i, new ItemStack(patches.get(i)));
        c.check(table.problem() != null, "a wrong patch: can't stitch");
        table.setItem(DesignerTableBlockEntity.PATCHES, new ItemStack(patches.getFirst()));
        c.check(table.problem() == null, "the right patches, Leather and Iron needles: ready");
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.IRON_SEWING_NEEDLE.get(), DesignerTableBlockEntity.NEEDLES_USED - 1));
        c.check(table.problem() != null, "too few needles: can't stitch");
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.DIAMOND_SEWING_NEEDLE.get(), 5));
        c.check(table.problem() != null, "a Standard bag takes Iron needles, not Diamond");
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.IRON_SEWING_NEEDLE.get(), 5));
        table.make(player);
        ItemStack bag = table.getItem(DesignerTableBlockEntity.OUTPUT);
        c.check(bag.is(ModItems.BACKPACK.get()), "it makes a Backpack");
        c.check(table.getItem(DesignerTableBlockEntity.PATCHES).isEmpty() && table.getItem(DesignerTableBlockEntity.LEATHER).getCount() == 1,
            "the patches and one Leather are used");
        c.check(table.getItem(DesignerTableBlockEntity.NEEDLE).getCount() == 5 - DesignerTableBlockEntity.NEEDLES_USED, "stitching a bag uses up needles");
        c.level().removeBlock(at, false);
    }

    // Bags with groups of slots (each takes its own kind of thing), and the pet hats: made at the Designer Table, worn
    // by a pet from the owner's inventory, and what each does
    private static void mixedBagsAndHats(GameTests.Checks c) {
        ServerPlayer player = c.player();
        Back.set(player, new ItemStack(ModItems.LOUIS_VUITTON_BAG.get()));
        c.check(bagSlot(player, 13).isActive() && !bagSlot(player, 14).isActive(), "a Louis Vuitton Bag has 14 slots");
        c.check(bagSlot(player, 0).mayPlace(new ItemStack(Items.BREAD)) && !bagSlot(player, 0).mayPlace(new ItemStack(Items.DIRT)), "its first 4 take food or water");
        c.check(bagSlot(player, 4).mayPlace(new ItemStack(Items.DIRT)), "the next 6 take anything");
        c.check(bagSlot(player, 10).mayPlace(new ItemStack(Items.IRON_PICKAXE)) && !bagSlot(player, 10).mayPlace(new ItemStack(Items.DIRT)), "the last 4 take weapons and tools");
        Back.set(player, new ItemStack(ModItems.PRADA_BAG.get()));
        c.check(bagSlot(player, 0).mayPlace(new ItemStack(Items.DIAMOND)) && bagSlot(player, 0).mayPlace(new ItemStack(Items.IRON_ORE))
            && !bagSlot(player, 0).mayPlace(new ItemStack(Items.BREAD)), "a Prada Bag's first 10 take gems and ores");
        Back.set(player, new ItemStack(ModItems.FANCY_SEED_SATCHEL.get()));
        c.check(bagSlot(player, 14).isActive() && bagSlot(player, 0).mayPlace(new ItemStack(Items.POPPY)), "a Fancy Seed Satchel has 15 slots and takes flowers");
        Back.set(player, ItemStack.EMPTY);

        // a hat made at the table
        BlockPos at = c.helper.absolutePos(new BlockPos(1, 2, 3));
        c.level().setBlockAndUpdate(at, ModBlocks.DESIGNER_TABLE.get().defaultBlockState());
        DesignerTableBlockEntity table = (DesignerTableBlockEntity) c.level().getBlockEntity(at);
        table.choose(Design.all().indexOf(Hat.GUCCI_TOP_HAT));
        table.setItem(DesignerTableBlockEntity.LEATHER, new ItemStack(Items.LEATHER));
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.IRON_SEWING_NEEDLE.get(), DesignerTableBlockEntity.NEEDLES_USED));
        List<Item> patches = Hat.GUCCI_TOP_HAT.patches();
        for (int i = 0; i < patches.size(); i++) table.setItem(DesignerTableBlockEntity.PATCHES + i, new ItemStack(patches.get(i)));
        c.check(table.problem() != null, "a hat won't stitch with Iron needles");
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.DIAMOND_SEWING_NEEDLE.get(), DesignerTableBlockEntity.NEEDLES_USED));
        table.make(player);
        c.check(table.getItem(DesignerTableBlockEntity.OUTPUT).is(ModItems.GUCCI_TOP_HAT.get()), "the Designer Table makes a Gucci Top Hat");
        c.level().removeBlock(at, false);

        // on a pet
        net.minecraft.world.entity.animal.Animal pig = (net.minecraft.world.entity.animal.Animal) net.minecraft.world.entity.EntityTypes.PIG.create(c.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        net.minecraft.world.phys.Vec3 p = c.at(2.5, 2, 2.5);
        pig.snapTo(p.x, p.y, p.z, 0, 0);
        c.level().addFreshEntity(pig);
        ServerPlayer trainer = c.player();
        trainer.getData(com.alexh.capitalism.core.ModAttachments.JOBS.get()).add(com.alexh.capitalism.occupation.Job.PET_TRAINER);
        trainer.experienceLevel = 100;
        trainer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.TRAINING_STICK.get()));
        ModItems.TRAINING_STICK.get().interactLivingEntity(trainer.getMainHandItem(), trainer, pig, net.minecraft.world.InteractionHand.MAIN_HAND);
        com.alexh.capitalism.pets.Pets.claim(pig, player);
        player.getInventory().add(new ItemStack(ModItems.GUCCI_TOP_HAT.get()));
        com.alexh.capitalism.pets.Pets.wearHat(player, pig.getId(), Hat.GUCCI_TOP_HAT);
        com.alexh.capitalism.pets.PetData data = com.alexh.capitalism.pets.Pets.data(pig);
        c.check(data.hat() == Hat.GUCCI_TOP_HAT && !player.getInventory().contains(new ItemStack(ModItems.GUCCI_TOP_HAT.get())), "the owner puts the hat on (it leaves their inventory)");
        c.check(com.alexh.capitalism.pets.Pets.hungerPerSecond(data) < com.alexh.capitalism.pets.Pets.HUNGER_PER_SECOND, "a Top Hat: hunger drops slower");
        com.alexh.capitalism.pets.Pets.setHat(pig, data, Hat.BURBERRY_SANTA_HAT);
        c.check(com.alexh.capitalism.pets.Pets.thirstPerSecond(data) < com.alexh.capitalism.pets.Pets.THIRST_PER_SECOND, "a Santa Hat: thirst drops slower");
        com.alexh.capitalism.pets.Pets.setHat(pig, data, Hat.LOUIS_VUITTON_CAP);
        c.check(com.alexh.capitalism.pets.Pets.hurtSeconds(data) == 2 * com.alexh.capitalism.pets.Pets.HURT_SECONDS, "a Baseball Cap: starving hurts half as often");
        float health = pig.getMaxHealth();
        com.alexh.capitalism.pets.Pets.setHat(pig, data, Hat.PRADA_FEDORA);
        c.check(pig.getMaxHealth() == health + 4 && data.max() == data.size() + 4, "a Fedora: 2 more hearts, drumsticks and water drops");
        // the Feeding Hat (only from the Traveling Merchant): always full, never thirsty; and not a Designer's design
        com.alexh.capitalism.pets.Pets.setHat(pig, data, Hat.FEEDING_HAT);
        data.setHunger(1);
        data.setThirst(1);
        com.alexh.capitalism.pets.Pets.second(pig);
        com.alexh.capitalism.pets.PetData fed = com.alexh.capitalism.pets.Pets.data(pig);
        c.check(fed.hunger() == fed.max() && fed.thirst() == fed.max(), "a Feeding Hat: the pet is always full and never thirsty");
        c.check(!Design.all().contains(Hat.FEEDING_HAT) && !Design.all().contains(Bag.TRAVELERS_BAG), "the Feeding Hat and the Traveler's Bag aren't Designer designs");
        com.alexh.capitalism.pets.Pets.setHat(pig, com.alexh.capitalism.pets.Pets.data(pig), Hat.PRADA_FEDORA);
        com.alexh.capitalism.pets.Pets.wearHat(player, pig.getId(), null);
        c.check(data.hat() == null && pig.getMaxHealth() == health && player.getInventory().contains(new ItemStack(ModItems.PRADA_FEDORA.get())),
            "taking it off gives it back and the extra hearts go");
        pig.discard();
    }

    // A bag on an Armor Stand (back/StandDisplay): right-click puts it on its back (one), sneak + empty hand takes it
    // back, and breaking the stand drops it
    private static void stand(GameTests.Checks c) {
        ServerPlayer p = c.player();
        var stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(c.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        net.minecraft.world.phys.Vec3 at = c.at(2, 1, 2);
        stand.snapTo(at.x, at.y, at.z, 0, 0);
        c.level().addFreshEntity(stand);
        p.snapTo(at.x + 1, at.y, at.z, 90, 0);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.LOUIS_VUITTON_BAG.get()));
        p.interactOn(stand, net.minecraft.world.InteractionHand.MAIN_HAND, at.add(0, 1, 0));
        c.check(com.alexh.capitalism.back.StandDisplay.get(stand).is(ModItems.LOUIS_VUITTON_BAG.get()) && p.getMainHandItem().isEmpty(),
            "right-clicking a stand with a bag puts it on the stand's back");
        c.check(!com.alexh.capitalism.back.StandDisplay.displayable(new ItemStack(ModItems.ANIMAL_BJORN.get()))
            && com.alexh.capitalism.back.StandDisplay.displayable(new ItemStack(ModItems.PHOENIX_WINGS.get())), "wings go on a stand, an Animal Bjorn doesn't");
        p.setShiftKeyDown(true);
        p.interactOn(stand, net.minecraft.world.InteractionHand.MAIN_HAND, at.add(0, 1, 0));
        p.setShiftKeyDown(false);
        c.check(com.alexh.capitalism.back.StandDisplay.get(stand).isEmpty() && p.getInventory().contains(new ItemStack(ModItems.LOUIS_VUITTON_BAG.get())),
            "sneak + right-click with an empty hand takes it back");
        com.alexh.capitalism.back.StandDisplay.set(stand, new ItemStack(ModItems.GUCCI_BAG.get()));
        stand.kill(c.level(), p);
        boolean dropped = !c.level().getEntitiesOfClass(ItemEntity.class, stand.getBoundingBox().inflate(3), e -> e.getItem().is(ModItems.GUCCI_BAG.get())).isEmpty();
        c.check(dropped, "breaking the stand drops the bag on its back");
    }

    // Noise-Cancelling Headphones (Headphones): the last design, in the Hats tab, as hard as the Prada Bag, made at the
    // table, worn on the head. (The muting itself is client-side: client/HeadphonesSound.) And the Cooling Vent block.
    private static void headphones(GameTests.Checks c) {
        List<Design> all = Design.all();
        c.check(all.getLast() == Headphones.HEADPHONES && all.indexOf(GenderHat.GENDER_HAT) == all.size() - 2,
            "the Headphones are the last design, the Gender Hat just before (saved choices keep their place)");
        c.check(Design.inLine(Design.Line.HATS).contains(Headphones.HEADPHONES), "in the Hats tab");
        List<Item> patches = Headphones.HEADPHONES.patches();
        long luxury = patches.stream().filter(p -> p == ModItems.PRADA_PATCH.get() || p == ModItems.GUCCI_PATCH.get()).count();
        c.check(patches.size() == Bag.PRADA_BAG.patches().size() && luxury == 3, "as hard as the Prada Bag: 6 patches, 3 Luxury");
        c.check(DesignerTableBlockEntity.needleFor(Headphones.HEADPHONES) == ModItems.DIAMOND_SEWING_NEEDLE.get(), "Diamond needles");

        ServerPlayer player = c.player();
        player.getData(com.alexh.capitalism.core.ModAttachments.JOBS.get()).add(com.alexh.capitalism.occupation.Job.DESIGNER);
        BlockPos at = c.helper.absolutePos(new BlockPos(1, 2, 3));
        c.level().setBlockAndUpdate(at, ModBlocks.DESIGNER_TABLE.get().defaultBlockState());
        DesignerTableBlockEntity table = (DesignerTableBlockEntity) c.level().getBlockEntity(at);
        table.choose(all.indexOf(Headphones.HEADPHONES));
        table.setItem(DesignerTableBlockEntity.LEATHER, new ItemStack(Items.LEATHER));
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.DIAMOND_SEWING_NEEDLE.get(), DesignerTableBlockEntity.NEEDLES_USED));
        for (int i = 0; i < patches.size(); i++) table.setItem(DesignerTableBlockEntity.PATCHES + i, new ItemStack(patches.get(i)));
        table.make(player);
        ItemStack made = table.getItem(DesignerTableBlockEntity.OUTPUT);
        c.check(made.is(ModItems.NOISE_CANCELLING_HEADPHONES.get()), "the Designer Table makes Noise-Cancelling Headphones");
        var equip = made.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
        c.check(equip != null && equip.slot() == net.minecraft.world.entity.EquipmentSlot.HEAD, "worn on the head");
        c.level().removeBlock(at, false);

        // the Cooling Vent: placed, mined with a pickaxe, drops itself
        c.level().setBlockAndUpdate(at, ModBlocks.COOLING_VENT.get().defaultBlockState());
        c.check(c.level().getBlockState(at).is(ModBlocks.COOLING_VENT.get())
            && c.level().getBlockState(at).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), "a Cooling Vent places and is mined with a pickaxe");
        c.check(ModItems.COOLING_VENT.get().getBlock() == ModBlocks.COOLING_VENT.get(), "it has an item");
        c.level().removeBlock(at, false);
    }
    // The Gender Hat (GenderHat, VillagerLook): made at the table, used the way a player does (the interact event)
    private static void genderHat(GameTests.Checks c) {
        List<Design> all = Design.all();
        c.check(all.get(all.size() - 2) == GenderHat.GENDER_HAT && Design.inLine(Design.Line.HATS).contains(GenderHat.GENDER_HAT),
            "the Gender Hat is a design in the Hats tab, after every other one but the Headphones (saved choices keep their place)");
        c.check(all.indexOf(Hat.PRADA_FEDORA) == all.size() - 3, "the pet hats are where they were");

        // made at the Designer Table, like the pet hats
        ServerPlayer player = c.player();
        player.getData(com.alexh.capitalism.core.ModAttachments.JOBS.get()).add(com.alexh.capitalism.occupation.Job.DESIGNER);
        BlockPos at = c.helper.absolutePos(new BlockPos(1, 2, 3));
        c.level().setBlockAndUpdate(at, ModBlocks.DESIGNER_TABLE.get().defaultBlockState());
        DesignerTableBlockEntity table = (DesignerTableBlockEntity) c.level().getBlockEntity(at);
        table.choose(all.indexOf(GenderHat.GENDER_HAT));
        table.setItem(DesignerTableBlockEntity.LEATHER, new ItemStack(Items.LEATHER));
        table.setItem(DesignerTableBlockEntity.NEEDLE, new ItemStack(ModItems.DIAMOND_SEWING_NEEDLE.get(), DesignerTableBlockEntity.NEEDLES_USED));
        List<Item> patches = GenderHat.GENDER_HAT.patches();
        for (int i = 0; i < patches.size(); i++) table.setItem(DesignerTableBlockEntity.PATCHES + i, new ItemStack(patches.get(i)));
        table.make(player);
        c.check(table.getItem(DesignerTableBlockEntity.OUTPUT).is(ModItems.GENDER_HAT.get()), "the Designer Table makes a Gender Hat");
        c.level().removeBlock(at, false);

        // the looks: 20, each with its own id, names and texture
        java.util.Set<String> ids = new java.util.HashSet<>();
        boolean named = true, drawn = true;
        for (VillagerLook look : VillagerLook.values()) {
            ids.add(look.id);
            named &= look.names.size() >= 4;
            drawn &= VillagerLook.class.getResource("/assets/capitalism/textures/entity/villager_look/" + look.id + ".png") != null
                && VillagerLook.class.getResource("/assets/capitalism/textures/entity/villager_look/hair_" + look.id + ".png") != null;
        }
        c.check(VillagerLook.values().length == 21 && ids.size() == 21, "21 looks (20 and the Rich Wife), each its own");
        c.check(named, "every look has at least 4 names");
        c.check(drawn, "every look has its textures (her look and her hair)");

        // on a villager: a look, a name, the hat used up, her job untouched
        net.minecraft.world.entity.npc.villager.Villager villager = villager(c, false);
        var job = villager.getVillagerData();
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.GENDER_HAT.get(), 2));
        var result = interact(player, villager);
        VillagerLook look = VillagerLook.of(villager);
        c.check(result.consumesAction() && player.containerMenu == player.inventoryMenu, "the hat on a villager: her trading screen doesn't open");
        c.check(look != null && villager.getCustomName() != null && look.names.contains(villager.getCustomName().getString()),
            "she gets a look and one of its names (" + look + ", " + villager.getName().getString() + ")");
        c.check(player.getMainHandItem().getCount() == 1, "the hat is used up");
        c.check(villager.getVillagerData().equals(job), "her job and trades stay the same");

        // again: nothing changes, the hat is kept
        String name = villager.getName().getString();
        interact(player, villager);
        c.check(VillagerLook.of(villager) == look && villager.getName().getString().equals(name) && player.getMainHandItem().getCount() == 1,
            "a second hat on her: no change, the hat kept");

        // saved with the world
        net.minecraft.world.level.storage.TagValueOutput out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, villager.registryAccess());
        villager.saveWithoutId(out);
        net.minecraft.world.entity.Entity loaded = net.minecraft.world.entity.EntityType.create(net.minecraft.world.entity.EntityTypes.VILLAGER,
            net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, c.level().registryAccess(), out.buildResult()),
            c.level(), net.minecraft.world.entity.EntitySpawnReason.LOAD).orElse(null);
        c.check(loaded instanceof net.minecraft.world.entity.npc.villager.Villager v && VillagerLook.of(v) == look && v.getName().getString().equals(name),
            "her look and name are saved with the world");
        if (loaded != null) loaded.discard();

        // a baby villager: refused, hat kept
        net.minecraft.world.entity.npc.villager.Villager baby = villager(c, true);
        interact(player, baby);
        c.check(VillagerLook.of(baby) == null && baby.getCustomName() == null && player.getMainHandItem().getCount() == 1, "a baby villager: no look, the hat kept");

        // a pig: nothing, the hat kept
        net.minecraft.world.entity.animal.Animal pig = (net.minecraft.world.entity.animal.Animal) net.minecraft.world.entity.EntityTypes.PIG.create(c.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        net.minecraft.world.phys.Vec3 p = c.at(2.5, 2, 2.5);
        pig.snapTo(p.x, p.y, p.z, 0, 0);
        c.level().addFreshEntity(pig);
        interact(player, pig);
        c.check(pig.getCustomName() == null && player.getMainHandItem().getCount() == 1, "on a pig: nothing happens, the hat kept");

        // a fresh villager never has a look
        net.minecraft.world.entity.npc.villager.Villager plain = villager(c, false);
        c.check(VillagerLook.of(plain) == null, "a villager without the hat has no look");
        villager.discard();
        baby.discard();
        plain.discard();
        pig.discard();
    }

    private static net.minecraft.world.entity.npc.villager.Villager villager(GameTests.Checks c, boolean baby) {
        var v = net.minecraft.world.entity.EntityTypes.VILLAGER.create(c.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        net.minecraft.world.phys.Vec3 p = c.at(3.5, 2, 2.5);
        v.snapTo(p.x, p.y, p.z, 0, 0);
        v.setNoAi(true);
        if (baby) v.setAge(-24000);
        c.level().addFreshEntity(v);
        return v;
    }

    // a right-click on it with what's in the main hand, the way the game does it (the interact event first)
    private static net.minecraft.world.InteractionResult interact(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        return player.interactOn(target, net.minecraft.world.InteractionHand.MAIN_HAND, target.position().add(0, 1, 0));
    }

    // The Rich Wife (RichWife): the rarest look; a Gold Ingot a day for her Loyalty, or she leaves
    private static void richWife(GameTests.Checks c) {
        // the odds: 1 hat in 50, the others evenly
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(7);
        java.util.Map<VillagerLook, Integer> counts = new java.util.EnumMap<>(VillagerLook.class);
        for (int i = 0; i < 50000; i++) counts.merge(VillagerLook.pick(random), 1, Integer::sum);
        int wives = counts.getOrDefault(VillagerLook.RICH_WIFE, 0);
        int fewestOther = Integer.MAX_VALUE;
        for (VillagerLook look : VillagerLook.values()) if (look != VillagerLook.RICH_WIFE) fewestOther = Math.min(fewestOther, counts.getOrDefault(look, 0));
        c.check(wives >= 800 && wives <= 1200, "the Rich Wife comes out of about 1 hat in 50 (" + wives + " of 50000)");
        c.check(fewestOther > wives * 2, "she's the rarest look (the rarest other: " + fewestOther + ")");

        // married: today's free, her Loyalty trade is up
        ServerPlayer player = c.player();
        var wife = villager(c, false);
        wife.setData(com.alexh.capitalism.core.ModAttachments.VILLAGER_LOOK, VillagerLook.RICH_WIFE.ordinal());
        RichWife.married(wife);
        long today = RichWife.today(c.level());
        var offer = RichWife.loyaltyOffer(wife);
        c.check(RichWife.paidDay(wife) == today, "the day she gets the hat is on the house");
        c.check(offer != null && offer.getCostA().is(Items.GOLD_INGOT) && offer.getCostA().getCount() == 1 && offer.getResult().is(ModItems.LOYALTY.get()),
            "among her trades: 1 Gold Ingot for Loyalty");
        c.check(wife.getOffers().stream().filter(o -> o.getResult().is(ModItems.LOYALTY.get())).count() == 1, "only one Loyalty trade, however often it's checked");

        // paid through the real trade event
        wife.setData(com.alexh.capitalism.core.ModAttachments.RICH_WIFE_PAID, today - 1);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent(player, offer, wife));
        c.check(RichWife.paidDay(wife) == today, "a Loyalty trade pays her for today");

        // paid yesterday: she stays (and her trade is ready again)
        wife.setData(com.alexh.capitalism.core.ModAttachments.RICH_WIFE_PAID, today - 1);
        offer.increaseUses();
        RichWife.check(wife, c.level());
        c.check(!wife.isRemoved(), "paid yesterday: she's still here");
        c.check(offer.getUses() == 0, "a new day: her Loyalty trade can be bought again");

        // a whole day without gold: she leaves
        wife.setData(com.alexh.capitalism.core.ModAttachments.RICH_WIFE_PAID, today - 2);
        RichWife.check(wife, c.level());
        c.check(wife.isRemoved(), "a whole day unpaid: she packs her bags and leaves");

        // other ladies don't want gold
        var plain = villager(c, false);
        plain.setData(com.alexh.capitalism.core.ModAttachments.VILLAGER_LOOK, VillagerLook.NUN.ordinal());
        c.check(!RichWife.is(plain) && plain.getOffers().stream().noneMatch(o -> o.getResult().is(ModItems.LOYALTY.get())), "other looks have no Loyalty trade");
        plain.discard();
    }
}
