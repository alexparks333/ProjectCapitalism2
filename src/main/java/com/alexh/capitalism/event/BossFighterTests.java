package com.alexh.capitalism.event;

import com.alexh.capitalism.core.ModEntities;
import com.alexh.capitalism.gametest.GameTests;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;

// Bosses fought together (BossFighters, Events.md > Fighting together): real hits on real bosses.
public final class BossFighterTests {

    static {
        GameTests.register("boss_fighters", BossFighterTests::fighters);
    }

    private BossFighterTests() {
    }

    public static void init() {
    }

    private static <T extends Mob> T spawn(GameTests.Checks c, EntityType<T> type) {
        T boss = type.create(c.level(), EntitySpawnReason.COMMAND);
        Vec3 at = c.at(4.5, 2, 2.5);
        boss.snapTo(at.x, at.y, at.z, 0, 0);
        boss.setNoAi(true);
        c.level().addFreshEntity(boss);
        return boss;
    }

    // no hurt cooldown left from the last hit (a real fight's hits come half a second apart)
    private static void ready(LivingEntity boss) {
        try {
            java.lang.reflect.Field f = LivingEntity.class.getDeclaredField("damageCooldownTime");
            f.setAccessible(true);
            f.setInt(boss, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // a player's hit of `amount` (no weapon), the health it really took off
    private static float hit(GameTests.Checks c, LivingEntity boss, ServerPlayer p, float amount) {
        ready(boss);
        float before = boss.getHealth();
        boss.hurtServer(c.level(), c.level().damageSources().playerAttack(p), amount);
        return before - boss.getHealth();
    }

    private static float hitBy(GameTests.Checks c, LivingEntity boss, net.minecraft.world.damagesource.DamageSource source, float amount) {
        ready(boss);
        float before = boss.getHealth();
        boss.hurtServer(c.level(), source, amount);
        return before - boss.getHealth();
    }

    private static void fighters(GameTests.Checks c) {
        // the multiplier: +75% for each fighter past the first, 8 counted at most (the defaults)
        c.near(BossFighters.multiplier(0), 1.0, 0.001, "nobody hit it: normal");
        c.near(BossFighters.multiplier(1), 1.0, 0.001, "1 fighter: 100%");
        c.near(BossFighters.multiplier(2), 1.75, 0.001, "2 fighters: 175%");
        c.near(BossFighters.multiplier(3), 2.5, 0.001, "3 fighters: 250%");
        c.near(BossFighters.multiplier(7), 5.5, 0.001, "7 fighters: 550%");
        c.near(BossFighters.multiplier(8), 6.25, 0.001, "8 fighters: 625%");
        c.near(BossFighters.multiplier(20), 6.25, 0.001, "20 fighters count as 8: 625%");

        // which mobs are bosses
        var level = c.level();
        c.check(BossFighters.isBoss(ModEntities.CRIMSON_REVENANT.get().create(level, EntitySpawnReason.COMMAND))
                && BossFighters.isBoss(ModEntities.GOREFANG.get().create(level, EntitySpawnReason.COMMAND))
                && BossFighters.isBoss(ModEntities.SANGUINE_WITCH.get().create(level, EntitySpawnReason.COMMAND))
                && BossFighters.isBoss(ModEntities.SAND_CRAB.get().create(level, EntitySpawnReason.COMMAND))
                && BossFighters.isBoss(ModEntities.MEGALODON.get().create(level, EntitySpawnReason.COMMAND)),
            "the Blood Moon's three, the Sand Crab and the Megalodon scale");
        c.check(!BossFighters.isBoss(net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND)),
            "a Zombie doesn't");

        for (EntityType<? extends Mob> type : List.<EntityType<? extends Mob>>of(ModEntities.GOREFANG.get(), ModEntities.CRIMSON_REVENANT.get())) {
            Mob boss = spawn(c, type);
            String name = boss.getName().getString();
            float maxHp = boss.getMaxHealth();
            ServerPlayer a = c.player(), b = c.player(), d = c.player();

            // alone: the hit as it always was (and the Blood Moon's heartbeat stops at the first player's hit)
            BloodMoon.testHeartBeating();
            float solo = hit(c, boss, a, 10);
            c.check(BloodMoon.heartStopped(), name + ": hit by a player, the Blood Moon heartbeat stops");
            c.check(solo > 0, name + ": a hit does damage (" + solo + ")");
            c.check(BossFighters.fighters(boss).size() == 1, name + ": one fighter after one player's hit");

            // three hitting: each hit does 1/2.5
            hit(c, boss, b, 10);
            hit(c, boss, d, 10);
            c.check(BossFighters.fighters(boss).size() == 3, name + ": three fighters (" + BossFighters.fighters(boss).size() + ")");
            float three = hit(c, boss, a, 10);
            c.near(three, solo / 2.5, 0.02, name + ": with 3 fighters a hit does 1/2.5 (" + solo + " -> " + three + ")");
            c.check(boss.getMaxHealth() == maxHp, name + ": its health bar never changes (" + boss.getMaxHealth() + ")");

            // a pet's or a mob's hit (not a player): divided the same, never counted as a fighter
            float mob = hitBy(c, boss, c.level().damageSources().generic(), 10);
            c.check(BossFighters.fighters(boss).size() == 3, name + ": other damage doesn't add a fighter");

            // one walks away (past 64 blocks): 1.75 at once, the health untouched
            float hpBefore = boss.getHealth();
            d.snapTo(d.getX() + 100, d.getY(), d.getZ(), 0, 0);
            c.check(boss.getHealth() == hpBefore, name + ": someone leaving doesn't change its health");
            float two = hit(c, boss, a, 10);
            c.check(BossFighters.fighters(boss).size() == 2, name + ": out of range, not a fighter any more");
            c.near(two, solo / 1.75, 0.02, name + ": with 2 fighters a hit does 1/1.75 (" + two + ")");

            // one stops hitting for more than a minute: not a fighter
            BossFighters.recordAt(boss, b, level.getGameTime() - BossFighters.WINDOW_TICKS - 1);
            c.check(BossFighters.fighters(boss).size() == 1, name + ": a minute without a hit, not a fighter any more");
            float alone = hit(c, boss, a, 10);
            c.near(alone, solo, 0.02, name + ": alone again, a hit is back to normal (" + alone + ")");

            // a dead player isn't a fighter
            hit(c, boss, b, 10);
            c.check(BossFighters.fighters(boss).size() == 2, name + ": the second player hits again, 2 fighters");
            b.setHealth(0);
            c.check(BossFighters.fighters(boss).size() == 1, name + ": a dead player isn't a fighter");

            // the generic hit with nobody else fighting: the 3-fighter one was 1/2.5 of it
            BossFighters.forget(boss);
            float mobAlone = hitBy(c, boss, c.level().damageSources().generic(), 10);
            c.near(mob, mobAlone / 2.5, 0.02, name + ": a non-player hit is divided too (" + mobAlone + " -> " + mob + ")");
            boss.discard();
        }

        // a Zombie: no scaling, whoever hits it
        Mob zombie = spawn(c, net.minecraft.world.entity.EntityTypes.ZOMBIE);
        ServerPlayer x = c.player(), y = c.player();
        float z1 = hit(c, zombie, x, 4);
        hit(c, zombie, y, 4);
        float z2 = hit(c, zombie, x, 4);
        c.near(z2, z1, 0.01, "a Zombie hit by 2 players takes the same damage (" + z1 + ", " + z2 + ")");
        zombie.discard();
    }
}
