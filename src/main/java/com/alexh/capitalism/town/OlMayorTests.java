package com.alexh.capitalism.town;

import com.alexh.capitalism.calendar.Calendar;
import com.alexh.capitalism.core.ModAttachments;
import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.core.ModItems;
import com.alexh.capitalism.economy.GoldMoney;
import com.alexh.capitalism.gametest.GameTests;
import com.alexh.capitalism.player.ThirstData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombifiedPiglin;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.UUID;

// The Ol' Mayor (OlMayor.md): his story is each player's own; a delivery takes what it asks for (any of its kinds of
// fish) and pays; it can't be handed in short; the zombie chapter only counts zombies killed at night, after it
// started; the gold chapter takes the gold; the last chapter pays back with interest and gives the book and his key;
// his trunk sells only with the key and only for Raw Cod; the Mayoral Blessing is for good and brings food, water and
// hearts back in town; a Rocking Chair rocks when pushed and settles back; his name tag never shows through walls.
public final class OlMayorTests {

    static {
        GameTests.register("ol_mayor", OlMayorTests::story);
        GameTests.register("ol_mayor_trunk", OlMayorTests::trunk);
        GameTests.register("ol_mayor_gadgets", OlMayorTests::gadgets);
    }

    // his gadgets: in the trunk at their prices; the Ear Trumpet hears what's within 20 blocks (not you, not further)
    // and then rests; the Daylight Lantern's trail starts where you saw the sky, follows you, cuts loops, shrinks as you
    // walk back, is lost by a teleport or another dimension; the Cod Cannon fires a cod (only if you have one) and its
    // shot shoves what it hits
    private static void gadgets(GameTests.Checks c) {
        ServerLevel level = c.level();
        java.util.Map<Item, Integer> prices = new java.util.HashMap<>();
        for (OlMayorQuest.Ware w : OlMayorQuest.TRUNK) prices.put(w.stack().get().getItem(), w.cod());
        c.check(prices.getOrDefault(ModItems.EAR_TRUMPET.get(), -1) == 150 && prices.getOrDefault(ModItems.DAYLIGHT_LANTERN.get(), -1) == 120
            && prices.getOrDefault(ModItems.COD_CANNON.get(), -1) == 99 && prices.getOrDefault(ModItems.FOUNDERS_SPECTACLES.get(), -1) == 75
            && prices.getOrDefault(ModItems.FOUNDERS_HAT.get(), -1) == 45
            && prices.getOrDefault(ModItems.MOLTEN_SOCKET.get(), -1) == 80,
            "his trunk: Ear Trumpet 150, Daylight Lantern 120, Cod Cannon 99, Founder's Spectacles 75, Founder's Hat 45, a Molten Socket 80 cod (" + prices.size() + " things)");

        // the Molten Socket: one per player, ever
        ServerPlayer smith = c.player("socket-buyer", UUID.randomUUID());
        int socketAt = -1;
        for (int i = 0; i < OlMayorQuest.TRUNK.size(); i++) if (OlMayorQuest.TRUNK.get(i).stack().get().is(ModItems.MOLTEN_SOCKET.get())) socketAt = i;
        smith.getInventory().add(new ItemStack(ModItems.OL_MAYOR_KEY.get()));
        smith.getInventory().add(new ItemStack(Items.COD, 64));
        smith.getInventory().add(new ItemStack(Items.COD, 64));
        smith.getInventory().add(new ItemStack(Items.COD, 64));
        c.check(socketAt >= 0 && OlMayorQuest.buy(smith, socketAt) && count(smith, ModItems.MOLTEN_SOCKET.get()) == 1, "a Molten Socket for 80 cod");
        c.check(OlMayorQuest.soldOut(smith, OlMayorQuest.TRUNK.get(socketAt)) && !OlMayorQuest.buy(smith, socketAt)
            && count(smith, ModItems.MOLTEN_SOCKET.get()) == 1 && count(smith, Items.COD) == 192 - 80, "...only one per player (the cod stays)");
        ServerPlayer other2 = c.player("socket-buyer-2", UUID.randomUUID());
        c.check(!OlMayorQuest.soldOut(other2, OlMayorQuest.TRUNK.get(socketAt)), "...someone else can still buy theirs");

        // ── the Ear Trumpet ──
        ServerPlayer p = c.player("listener", UUID.randomUUID());
        double x = p.getX();
        double y = p.getY() + 40.0;
        double z = p.getZ();
        p.teleportTo(x, y, z);
        Zombie near = still(new Zombie(EntityTypes.ZOMBIE, level), x + 12.0, y, z);
        Zombie far = still(new Zombie(EntityTypes.ZOMBIE, level), x + 26.0, y, z);
        var heard = OlMayorItems.EarTrumpet.earshot(p);
        c.check(heard.contains(near), "the trumpet hears a zombie 12 blocks away (through anything)");
        c.check(!heard.contains(far), "...not one 26 blocks away");
        c.check(!heard.contains(p), "...and not yourself");
        ItemStack trumpet = new ItemStack(ModItems.EAR_TRUMPET.get());
        OlMayorItems.EarTrumpet.listen(p, trumpet);
        c.check(p.getCooldowns().isOnCooldown(trumpet), "after listening it rests");
        near.discard();
        far.discard();

        // ── the Daylight Lantern's trail ──
        String ow = "minecraft:overworld";
        DaylightTrail.Trail t = DaylightTrail.Trail.NONE;
        t = DaylightTrail.step(t, ow, new BlockPos(0, 60, 0), false);
        c.check(!t.known(), "never seen the sky: no trail");
        t = DaylightTrail.step(t, ow, new BlockPos(0, 64, 0), true);
        c.check(t.crumbs().equals(java.util.List.of(new BlockPos(0, 64, 0))), "seeing the sky starts it there");
        // down a tunnel, 2 blocks a step, 20 steps east
        for (int i = 1; i <= 20; i++) t = DaylightTrail.step(t, ow, new BlockPos(i * 2, 60, 0), false);
        c.check(t.crumbs().size() == 21, "a crumb for every step underground (" + t.crumbs().size() + ")");
        c.check(DaylightTrail.step(t, ow, new BlockPos(40, 60, 1), false) == t, "...not for a shuffle on the spot");
        c.near(DaylightTrail.distanceBack(t.crumbs(), DaylightTrail.nearest(t.crumbs(), new net.minecraft.world.phys.Vec3(40.5, 60, 0.5))),
            Math.sqrt(4 + 16) + 38, 0.01, "the way back is the way you walked");
        // a loop: north 3 steps, west, then back south to an older crumb
        DaylightTrail.Trail before = t;
        t = DaylightTrail.step(t, ow, new BlockPos(40, 60, 3), false);
        t = DaylightTrail.step(t, ow, new BlockPos(40, 60, 6), false);
        t = DaylightTrail.step(t, ow, new BlockPos(36, 60, 6), false);
        t = DaylightTrail.step(t, ow, new BlockPos(34, 60, 3), false);
        t = DaylightTrail.step(t, ow, new BlockPos(34, 60, 1), false);
        c.check(t.crumbs().getLast().equals(new BlockPos(34, 60, 0)) && t.crumbs().size() == 18,
            "walking round a loop back to an older crumb cuts the loop off (" + t.crumbs().size() + " crumbs, last " + t.crumbs().getLast() + ")");
        // walking back toward the sky shrinks it
        t = DaylightTrail.step(t, ow, new BlockPos(20, 60, 0), false);
        c.check(t.crumbs().size() <= 11 && t.crumbs().getLast().distSqr(new BlockPos(20, 60, 0)) <= 4,
            "walking back the way you came shortens it, to right where you are (" + t.crumbs().size() + " crumbs)");
        c.check(!DaylightTrail.step(t, ow, new BlockPos(20, 60, 300), false).known(), "a teleport loses it");
        c.check(!DaylightTrail.step(t, "minecraft:the_nether", new BlockPos(20, 60, 2), false).known(), "...so does another dimension");
        c.check(before.crumbs().size() == 21, "(trails are never changed in place)");

        // ── the Cod Cannon ──
        ServerPlayer gunner = c.player("cod-gunner", UUID.randomUUID());
        gunner.teleportTo(x, y + 30.0, z);
        ItemStack cannon = new ItemStack(ModItems.COD_CANNON.get());
        gunner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cannon);
        var aabb = gunner.getBoundingBox().inflate(6.0);
        long now = level.getGameTime();
        c.check(!OlMayorItems.CodCannon.fire(gunner) && level.getEntitiesOfClass(CodShot.class, aabb).isEmpty(), "empty: it won't fire");
        c.check(!OlMayorItems.CodCannon.startReload(gunner) && OlMayorItems.CodCannon.reloadDone(cannon) < 0, "no Raw Cod: it can't be loaded");
        gunner.getInventory().add(new ItemStack(Items.COD, 3));
        c.check(OlMayorItems.CodCannon.startReload(gunner), "R: reloading");
        long done = OlMayorItems.CodCannon.reloadDone(cannon);
        c.check(done - level.getGameTime() == OlMayorItems.CodCannon.RELOAD_TICKS, "...for 2.5 seconds");
        c.check(!OlMayorItems.CodCannon.fire(gunner), "...and it can't fire while reloading");
        OlMayorItems.CodCannon.tickReload(cannon, gunner, done - 1);
        c.check(!OlMayorItems.CodCannon.loaded(cannon) && count(gunner, Items.COD) == 3, "not done a tick early");
        OlMayorItems.CodCannon.tickReload(cannon, gunner, done);
        c.check(OlMayorItems.CodCannon.loaded(cannon) && count(gunner, Items.COD) == 2, "loaded: one Raw Cod used up from the inventory");
        c.check(OlMayorItems.CodCannon.fire(gunner) && level.getEntitiesOfClass(CodShot.class, aabb).size() == 1 && !OlMayorItems.CodCannon.loaded(cannon),
            "it fires the cod, and it's empty again");
        c.check(!OlMayorItems.CodCannon.fire(gunner) && level.getEntitiesOfClass(CodShot.class, aabb).size() == 1, "one load, one shot");
        level.getEntitiesOfClass(CodShot.class, aabb).forEach(net.minecraft.world.entity.Entity::discard);
        // put away mid-reload: the reload's lost, the cod stays
        OlMayorItems.CodCannon.startReload(gunner);
        gunner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT));
        gunner.getInventory().setItem(8, cannon);
        OlMayorItems.CodCannon.tickReload(cannon, gunner, now + 1000);
        c.check(!OlMayorItems.CodCannon.loaded(cannon) && OlMayorItems.CodCannon.reloadDone(cannon) < 0 && count(gunner, Items.COD) == 2,
            "put away mid-reload: no load, and the cod's still yours");
        Zombie target = still(new Zombie(EntityTypes.ZOMBIE, level), x, y + 60.0, z);
        CodShot.shove(target, new net.minecraft.world.phys.Vec3(0.0, 0.0, 2.0));
        c.check(target.getDeltaMovement().z > 1.0 && target.getDeltaMovement().y > 0.2, "a cod shoves what it hits back and up (" + target.getDeltaMovement() + ")");
        target.discard();
    }

    private static Zombie still(Zombie zombie, double x, double y, double z) {
        zombie.setNoAi(true);
        zombie.setNoGravity(true);
        zombie.snapTo(x, y, z, 0.0F, 0.0F);
        zombie.level().addFreshEntity(zombie);
        return zombie;
    }

    private OlMayorTests() {
    }

    public static void init() {
    }

    private static long count(ServerPlayer p, Item item) {
        long n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    private static void setTime(ServerLevel level, long timeOfDay) {
        Calendar.setClock(level, Calendar.DAY_TICKS + timeOfDay);
        level.updateSkyBrightness();
    }

    private static void story(GameTests.Checks c) {
        ServerPlayer p = c.player("mayor-fan", UUID.randomUUID());
        ServerPlayer other = c.player("mayor-other", UUID.randomUUID());
        ServerLevel level = c.level();
        int total = OlMayorQuest.CHAPTERS.size();
        c.check(total == 7, "seven chapters (" + total + ")");

        OlMayor mayor = new OlMayor(ModEntities.OL_MAYOR.get(), level);
        c.check(mayor.isDiscrete(), "his name tag never shows through walls (discrete)");

        c.check(OlMayorQuest.chapter(p) == -1, "nobody's met him at first");
        OlMayorQuest.open(p);
        c.check(OlMayorQuest.chapter(p) == 0, "meeting him starts chapter 1");
        c.check(OlMayorQuest.chapter(other) == -1, "...for that player only");

        // 1: five fish, cod or salmon
        p.getInventory().add(new ItemStack(Items.COD, 3));
        c.check(!OlMayorQuest.turnIn(p) && OlMayorQuest.chapter(p) == 0, "three fish isn't enough");
        p.getInventory().add(new ItemStack(Items.SALMON, 3));
        c.check(OlMayorQuest.turnIn(p) && OlMayorQuest.chapter(p) == 1, "cod and salmon, five in all: chapter 2");
        c.check(count(p, Items.COD) + count(p, Items.SALMON) == 1, "he took exactly five fish (" + (count(p, Items.COD) + count(p, Items.SALMON)) + " left)");
        c.check(GoldMoney.carried(p) == GoldMoney.fromGold(1), "and paid 1 gold");

        // 2: eight leather
        p.getInventory().add(new ItemStack(Items.LEATHER, 7));
        c.check(!OlMayorQuest.turnIn(p), "seven leather isn't enough");
        p.getInventory().add(new ItemStack(Items.LEATHER, 1));
        c.check(OlMayorQuest.turnIn(p) && count(p, Items.LEATHER) == 0 && OlMayorQuest.chapter(p) == 2, "eight leather: taken, chapter 3");

        // 3: a clock
        p.getInventory().add(new ItemStack(Items.CLOCK));
        c.check(OlMayorQuest.turnIn(p) && OlMayorQuest.chapter(p) == 3, "a clock: chapter 4, Noises Above");

        // 4: ten zombies, at night only
        Zombie zombie = new Zombie(EntityTypes.ZOMBIE, level);
        setTime(level, 6000L);
        c.check(!OlMayorQuest.counted(p, zombie), "a zombie killed at noon doesn't count");
        setTime(level, 18000L);
        c.check(!OlMayorQuest.counted(p, new ZombifiedPiglin(EntityTypes.ZOMBIFIED_PIGLIN, level)), "a zombified piglin isn't a zombie");
        c.check(OlMayorQuest.counted(p, new Husk(EntityTypes.HUSK, level)), "a husk at midnight counts");
        for (int i = 0; i < 8; i++) OlMayorQuest.counted(p, zombie);
        c.check(!OlMayorQuest.turnIn(p), "nine isn't enough");
        c.check(!OlMayorQuest.counted(other, zombie), "(the other player isn't on that chapter: nothing counts)");
        OlMayorQuest.counted(p, zombie);
        c.check(!OlMayorQuest.counted(p, zombie), "past ten, they stop counting");
        setTime(level, 6000L);
        c.check(OlMayorQuest.turnIn(p) && OlMayorQuest.chapter(p) == 4, "ten zombies at night: chapter 5");

        // 5: ten gold, taken (the rewards so far, 7 gold, are spent first)
        c.check(GoldMoney.carried(p) == GoldMoney.fromGold(7), "the rewards so far: 7 gold (" + GoldMoney.format(GoldMoney.carried(p)) + ")");
        GoldMoney.take(p, GoldMoney.carried(p));
        GoldMoney.give(p, GoldMoney.fromGold(9));
        c.check(!OlMayorQuest.turnIn(p) && OlMayorQuest.chapter(p) == 4, "the tax can't be paid short (9 gold)");
        GoldMoney.give(p, GoldMoney.fromGold(1));
        c.check(OlMayorQuest.turnIn(p) && GoldMoney.carried(p) == 0 && OlMayorQuest.chapter(p) == 5, "10 gold handed over: chapter 6");
        c.check(!OlMayorQuest.hasKey(p), "no key yet");

        // 6: a diamond, then 15 gold back and the book (no key yet)
        p.getInventory().add(new ItemStack(Items.DIAMOND));
        c.check(OlMayorQuest.turnIn(p) && !OlMayorQuest.finished(p) && OlMayorQuest.chapter(p) == 6, "a diamond: chapter 7");
        c.check(GoldMoney.carried(p) == GoldMoney.fromGold(15), "his tax back with interest: 15 gold");
        c.check(count(p, Items.WRITTEN_BOOK) == 1, "a copy of The Founding of the Town");
        c.check(!OlMayorQuest.hasKey(p), "...but not his key yet");

        // 7: a Netherite Ingot for his key
        c.check(!OlMayorQuest.turnIn(p), "no Netherite Ingot: no key");
        p.getInventory().add(new ItemStack(Items.NETHERITE_INGOT));
        c.check(OlMayorQuest.turnIn(p) && OlMayorQuest.finished(p) && OlMayorQuest.chapter(p) == total, "a Netherite Ingot: the story's done");
        c.check(OlMayorQuest.hasKey(p) && count(p, ModItems.OL_MAYOR_KEY.get()) == 1 && count(p, Items.NETHERITE_INGOT) == 0, "...and the Ol' Mayor's Key");
        c.check(count(p, Items.WRITTEN_BOOK) == 1, "(still the one book)");
        c.check(!OlMayorQuest.turnIn(p), "nothing more to hand in");

        c.check(OlMayorQuest.chapter(other) == -1, "the other player still hasn't met him");
        OlMayorQuest.setChapter(p, -1);
        c.check(OlMayorQuest.chapter(p) == -1, "reset: as if they'd never met");
    }

    private static void trunk(GameTests.Checks c) {
        ServerPlayer p = c.player("trunk-shopper", UUID.randomUUID());
        ServerLevel level = c.level();
        int blessing = -1;
        int chair = -1;
        for (int i = 0; i < OlMayorQuest.TRUNK.size(); i++) {
            ItemStack s = OlMayorQuest.TRUNK.get(i).stack().get();
            if (s.is(ModItems.MAYORAL_BLESSING.get())) blessing = i;
            if (s.is(ModItems.ROCKING_CHAIR.get())) chair = i;
        }
        c.check(blessing >= 0 && chair >= 0, "his trunk has the Mayoral Blessing and a Rocking Chair");
        int price = OlMayorQuest.TRUNK.get(chair).cod();

        // the trunk: only with his key, only for Raw Cod (gold is no good)
        GoldMoney.give(p, GoldMoney.fromGold(500));
        p.getInventory().add(new ItemStack(Items.COD, price + 3));
        c.check(!OlMayorQuest.buy(p, chair), "without his key: nothing");
        p.getInventory().add(new ItemStack(ModItems.OL_MAYOR_KEY.get()));
        c.check(OlMayorQuest.buy(p, chair) && count(p, ModItems.ROCKING_CHAIR.get()) == 1 && count(p, Items.COD) == 3,
            "with the key: a Rocking Chair for " + price + " Raw Cod");
        c.check(GoldMoney.carried(p) == GoldMoney.fromGold(500), "...and not a nugget of gold");
        c.check(!OlMayorQuest.buy(p, blessing) && count(p, Items.COD) == 3, "not enough cod: no sale");
        c.check(count(p, ModItems.OL_MAYOR_KEY.get()) == 1, "the key stays yours");
        OlMayorTrunk trunk = new OlMayorTrunk(ModEntities.OL_MAYOR_TRUNK.get(), level);
        c.check(trunk.canBeCollidedWith(p) && trunk.isPickable() && !trunk.isPushable(), "the trunk is solid and can't be pushed");

        // the Mayoral Blessing: for good; food, water and hearts come back in town, not outside it
        c.check(!MayoralBlessing.has(p), "no blessing yet");
        c.check(MayoralBlessing.give(p) && MayoralBlessing.has(p), "reading it blesses you");
        c.check(!MayoralBlessing.give(p), "...only once");
        BlockPos town = Town.protectedArea().center(70);
        p.teleportTo(town.getX() + 0.5, 70, town.getZ() + 0.5);
        c.check(MayoralBlessing.inTown(p), "the middle of the town area is in town");
        p.setHealth(10.0F);
        p.getFoodData().setFoodLevel(10);
        ThirstData thirst = p.getData(ModAttachments.THIRST.get());
        thirst.drain(10.0F);
        float thirstBefore = thirst.getThirstF();
        MayoralBlessing.restore(p);
        c.check(p.getHealth() == 11.0F, "in town: half a heart back (" + p.getHealth() + ")");
        c.check(p.getFoodData().getFoodLevel() == 11, "...half a drumstick (" + p.getFoodData().getFoodLevel() + ")");
        c.check(thirst.getThirstF() > thirstBefore, "...and some water (" + thirstBefore + " -> " + thirst.getThirstF() + ")");
        p.getFoodData().setFoodLevel(thirst.foodCap);
        MayoralBlessing.restore(p);
        c.check(p.getFoodData().getFoodLevel() == thirst.foodCap, "never past a full bar");
        p.teleportTo(Town.protectedArea().maxX() + 40.5, 70, town.getZ() + 0.5);
        c.check(!MayoralBlessing.inTown(p), "out of town: no blessing");

        // a Rocking Chair: pushes tip it, it settles back on its own
        RockingChair rocking = new RockingChair(ModEntities.ROCKING_CHAIR.get(), level);
        for (int i = 0; i < 8; i++) rocking.step(RockingChair.PUSH);
        c.check(rocking.rockNow() > 0.05F, "pushing back tips it back (" + rocking.rockNow() + ")");
        boolean forward = false;
        for (int i = 0; i < 30; i++) {
            rocking.step(-RockingChair.PUSH);
            forward |= rocking.rockNow() < -0.05F;
        }
        c.check(forward, "pushing forward tips it forward");
        float max = 0.0F;
        for (int i = 0; i < 400; i++) {
            rocking.step(0.0F);
            max = Math.max(max, Math.abs(rocking.rockNow()));
        }
        c.check(max <= RockingChair.MAX_TIP && Math.abs(rocking.rockNow()) < 0.01F, "it never tips over, and comes to rest (" + rocking.rockNow() + ")");

        oldFaithful(c, p);
    }

    // Old Faithful: 10 cod; bites like Lure II; brings up only Cod and Salmon (the real fishing loot table, never junk,
    // treasure or a rare catch); never breaks; can't be enchanted. And the Founder's Hat is in the trunk.
    private static void oldFaithful(GameTests.Checks c, ServerPlayer p) {
        ServerLevel level = c.level();
        int rodAt = -1;
        int hatAt = -1;
        for (int i = 0; i < OlMayorQuest.TRUNK.size(); i++) {
            ItemStack s = OlMayorQuest.TRUNK.get(i).stack().get();
            if (s.is(ModItems.OLD_FAITHFUL.get())) rodAt = i;
            if (s.is(ModItems.FOUNDERS_HAT.get())) hatAt = i;
        }
        c.check(rodAt >= 0 && OlMayorQuest.TRUNK.get(rodAt).cod() == 10, "his trunk sells Old Faithful for 10 Raw Cod");
        c.check(hatAt >= 0, "...and the Founder's Hat");
        p.getInventory().add(new ItemStack(Items.COD, (int) (10 - count(p, Items.COD))));
        c.check(rodAt >= 0 && OlMayorQuest.buy(p, rodAt) && count(p, ModItems.OLD_FAITHFUL.get()) == 1 && count(p, Items.COD) == 0,
            "bought: Old Faithful for 10 cod");

        ItemStack rod = new ItemStack(ModItems.OLD_FAITHFUL.get());
        var lure = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
            .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LURE);
        c.check(!rod.isEnchantable(), "it can't go on an enchanting table");
        c.check(!rod.supportsEnchantment(lure) && !rod.isPrimaryItemFor(lure), "...or take a Lure book at an anvil");
        c.check(rod.has(net.minecraft.core.component.DataComponents.UNBREAKABLE), "it never breaks");

        // the bite: like Lure II (200 ticks off the wait)
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, rod);
        rod.use(level, p, net.minecraft.world.InteractionHand.MAIN_HAND);
        net.minecraft.world.entity.projectile.FishingHook hook = p.fishing;
        if (hook == null) {
            c.fail("Old Faithful: no bobber was cast");
            return;
        }
        try {
            java.lang.reflect.Field field = net.minecraft.world.entity.projectile.FishingHook.class.getDeclaredField("lureSpeed");
            field.setAccessible(true);
            c.check(field.getInt(hook) == (int) (OlMayorItems.OldFaithful.LURE_SECONDS * 20), "fish bite faster: like Lure II (" + field.getInt(hook) + " ticks off)");
        } catch (ReflectiveOperationException e) {
            c.fail("couldn't read the bobber's lure: " + e);
        }

        // the catch, from the real fishing loot table, as a cast would roll it (with lots of luck, to tempt treasure)
        var table = level.getServer().reloadableRegistries().getLootTable(net.minecraft.world.level.storage.loot.BuiltInLootTables.FISHING);
        java.util.Set<Item> caught = new java.util.HashSet<>();
        for (int i = 0; i < 300; i++) {
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, hook.position())
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, rod)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, hook)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ATTACKING_ENTITY, p)
                .withLuck(10.0F)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.FISHING);
            for (ItemStack s : table.getRandomItems(params)) caught.add(s.getItem());
        }
        hook.discard();
        c.check(caught.equals(java.util.Set.of(Items.COD, Items.SALMON)), "300 casts: only Cod and Salmon, and both (" + caught + ")");
    }
}
