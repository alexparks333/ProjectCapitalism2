package com.alexh.capitalism.cases;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.core.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;

// Grandpa Phoenix's weapon skins (Cases.md), only from his crates: a new LOOK for a sword or a bow, nothing else (same
// stats, enchantments kept). A skin is the first CUSTOM_MODEL_DATA string ("firebird"...); each vanilla sword's and the
// bow's item definition (assets/minecraft/items) picks the skin's model by it, falling back to the normal look.
//  - Skin Kit (a Rare Special): put a sword or bow in an anvil's left slot and the kit in the right: it comes out with
//    the kit's skin (1 level). The kit is used up. Skins: Firebird, Desert Camo, Gold Leaf.
//  - Firebird Sword / Firebird Bow (Rare Specials): a diamond sword / a bow with the Firebird skin on already.
//  - Firebird, anything with it: arrows from a Firebird bow leave a trail of embers, and whatever a Firebird weapon
//    kills goes up in a puff of ash and sparks.
// Textures by tools/make_weapon_skins.ps1 (recoloured from the vanilla sword and bow).
@EventBusSubscriber(modid = Capitalism.MODID)
public final class WeaponSkins {

    public enum Skin {
        // (each crate has one kit: Demolition the Bomb Site, Desert Camo Supply, Gold Leaf the Stash, Crimson Blood Moon, Purge
        // Night the Purge, Abyssal the Waterlogged. Firebird has no kit: only the Firebird Sword and Bow wear it. Add new
        // ones at the END)
        FIREBIRD("Firebird", 0xFF7A1A),
        DESERT_CAMO("Desert Camo", 0xC8A86A),
        GOLD_LEAF("Gold Leaf", 0xF2C94C),
        CRIMSON("Crimson Fang", 0xC81E2A),
        PURGE_NIGHT("Purge Night", 0xFF3355),
        ABYSSAL("Abyssal", 0x2FD8E0),
        DEMOLITION("Demolition", 0xE8C020);

        public final String label;
        public final int color;

        Skin(String label, int color) {
            this.label = label;
            this.color = color;
        }

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public static @Nullable Skin byId(String id) {
            for (Skin s : values()) if (s.id().equals(id)) return s;
            return null;
        }
    }

    // the anvil's price to put a skin on (levels)
    public static final int ANVIL_COST = 1;

    private WeaponSkins() {
    }

    // what can wear a skin: the vanilla swords, the bow, the vanilla pickaxes and axes, and every vanilla armour piece
    // (they all have skin models: assets/minecraft/items, tools/make_weapon_skins.ps1)
    public static boolean skinnable(ItemStack stack) {
        if (stack.isEmpty() || !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft")) return false;
        return stack.is(net.minecraft.tags.ItemTags.SWORDS) || stack.is(Items.BOW) || stack.is(net.minecraft.tags.ItemTags.PICKAXES)
            || stack.is(net.minecraft.tags.ItemTags.AXES) || armor(stack);
    }

    public static boolean armor(ItemStack stack) {
        return stack.is(net.minecraft.tags.ItemTags.HEAD_ARMOR) || stack.is(net.minecraft.tags.ItemTags.CHEST_ARMOR)
            || stack.is(net.minecraft.tags.ItemTags.LEG_ARMOR) || stack.is(net.minecraft.tags.ItemTags.FOOT_ARMOR);
    }

    // the skin on a weapon, tool, armour piece or a Skin Kit (null: none)
    public static @Nullable Skin skin(ItemStack stack) {
        CustomModelData data = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return data == null || data.strings().isEmpty() ? null : Skin.byId(data.strings().get(0));
    }

    // puts the skin on; worn armour also shows it (its equipment asset: assets/capitalism/equipment/skin_<skin>.json)
    public static ItemStack withSkin(ItemStack stack, Skin skin) {
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(skin.id()), List.of()));
        net.minecraft.world.item.equipment.Equippable worn = stack.get(DataComponents.EQUIPPABLE);
        if (worn != null && worn.assetId().isPresent() && !stack.is(ModItems.SKIN_KIT.get())) {
            var asset = net.minecraft.resources.ResourceKey.create(net.minecraft.world.item.equipment.EquipmentAssets.ROOT_ID,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(Capitalism.MODID, "skin_" + skin.id()));
            stack.set(DataComponents.EQUIPPABLE, new net.minecraft.world.item.equipment.Equippable(worn.slot(), worn.equipSound(), java.util.Optional.of(asset),
                worn.cameraOverlay(), worn.allowedEntities(), worn.dispensable(), worn.swappable(), worn.damageOnHurt(), worn.equipOnInteract(),
                worn.canBeSheared(), worn.shearingSound()));
        }
        return stack;
    }

    // ── his crate prizes ──

    public static ItemStack kit(Skin skin) {
        return withSkin(new ItemStack(ModItems.SKIN_KIT.get()), skin);
    }

    public static ItemStack firebirdSword() {
        ItemStack sword = withSkin(new ItemStack(Items.DIAMOND_SWORD), Skin.FIREBIRD);
        sword.set(DataComponents.ITEM_NAME, Component.literal("Firebird Sword"));
        return sword;
    }

    public static ItemStack firebirdBow() {
        ItemStack bow = withSkin(new ItemStack(Items.BOW), Skin.FIREBIRD);
        bow.set(DataComponents.ITEM_NAME, Component.literal("Firebird Bow"));
        return bow;
    }

    // ── the anvil: a sword or bow on the left, a Skin Kit on the right ──

    // what comes out (or EMPTY if these don't go together)
    public static ItemStack applied(ItemStack weapon, ItemStack kit) {
        Skin skin = kit.is(ModItems.SKIN_KIT.get()) ? skin(kit) : null;
        if (skin == null || !skinnable(weapon) || skin(weapon) == skin) return ItemStack.EMPTY;
        ItemStack out = withSkin(weapon.copyWithCount(1), skin);
        // a Firebird Sword / Bow re-skinned goes back to its own name (a name the player gave it stays)
        out.set(DataComponents.ITEM_NAME, out.getPrototype().get(DataComponents.ITEM_NAME));
        return out;
    }

    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        ItemStack out = applied(event.getLeft(), event.getRight());
        if (out.isEmpty()) return;
        String name = event.getName();
        if (name != null && !name.isBlank() && !name.equals(event.getLeft().getHoverName().getString())) {
            out.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        }
        event.setOutput(out);
        event.setXpCost(ANVIL_COST);
        event.setMaterialCost(1);
    }

    // ── Firebird (only the Firebird Sword and Bow wear it): real powers ──
    //  - CRUMBLE: what it kills doesn't fall over: it crumbles into a heap of grey ash where it stood (the body's whole
    //    shape fills with falling ash, smoke and embers, then it's gone; its drops are kept)
    //  - FIRESTORM: and every monster within KILL_BURST blocks of it catches fire (FIRE_SECONDS) and takes BURST_DAMAGE
    //  - FLAME WAVE (the sword): a strong hit (70% charged or more) sends a crescent of fire sweeping forward WAVE_LENGTH blocks; what it
    //    passes through burns and takes WAVE_DAMAGE (once every WAVE_COOLDOWN ticks)
    //  - PHOENIX ARROW (the bow): EVERY arrow bursts into fire where it lands (a fully drawn one flies on wings of flame and bursts bigger), burning
    //    and hurting everything within ARROW_BURST blocks (BURST_DAMAGE)
    // None of it breaks blocks or touches the town's NPCs (Grenade.npc); you never hurt yourself.
    public static final double KILL_BURST = 3.0;
    public static final double ARROW_BURST = 2.5;
    public static final float BURST_DAMAGE = 4.0F;
    public static final int FIRE_SECONDS = 4;
    public static final double WAVE_LENGTH = 6.0;
    public static final float WAVE_DAMAGE = 5.0F;
    public static final int WAVE_COOLDOWN = 20;

    private static final Set<AbstractArrow> FIREBIRD_ARROWS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<AbstractArrow> PHOENIX_ARROWS = Collections.newSetFromMap(new WeakHashMap<>());
    private static final List<LivingEntity> CRUMBLING = new java.util.ArrayList<>();
    private static final List<Wave> WAVES = new java.util.ArrayList<>();
    private static final java.util.Map<java.util.UUID, Long> WAVE_READY = new java.util.HashMap<>();

    // a flame wave on its way: from, the way it goes (flat), its owner, how far it's got, what it's already burnt
    private static final class Wave {
        final ServerLevel level;
        final net.minecraft.world.phys.Vec3 from;
        final net.minecraft.world.phys.Vec3 dir;
        final net.minecraft.world.entity.player.Player owner;
        final Set<LivingEntity> hit = new java.util.HashSet<>();
        int step;

        Wave(ServerLevel level, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 dir, net.minecraft.world.entity.player.Player owner) {
            this.level = level;
            this.from = from;
            this.dir = dir;
            this.owner = owner;
        }
    }

    static boolean firebird(@Nullable ItemStack stack) {
        return stack != null && skin(stack) == Skin.FIREBIRD;
    }

    // may a Firebird blast hurt this
    private static boolean target(LivingEntity e, net.minecraft.world.entity.@Nullable Entity owner) {
        return e.isAlive() && e != owner && !Grenade.npc(e) && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)
            && !com.alexh.capitalism.event.Purge.sheltered(e);   // the safe town: no fire on players, pets or animals in it
    }

    // fire and damage everything near this point (monsters only, or everything but you)
    static void blaze(ServerLevel level, net.minecraft.world.phys.Vec3 at, double radius, float damage, net.minecraft.world.entity.player.@Nullable Player owner, boolean monstersOnly) {
        var source = owner != null ? level.damageSources().playerAttack(owner) : level.damageSources().onFire();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius))) {
            if (!target(e, owner) || (monstersOnly && !(e instanceof net.minecraft.world.entity.monster.Enemy))) continue;
            if (e.position().distanceTo(at) > radius + e.getBbWidth()) continue;
            e.igniteForSeconds(FIRE_SECONDS);
            e.hurtServer(level, source, damage);
        }
        // a ring of fire rushing out, and a puff of flame in the middle
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI * 2 / 28;
            level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.2, at.z, 0, Math.cos(a), 0.05, Math.sin(a), radius * 0.09);
        }
        level.sendParticles(ParticleTypes.LAVA, at.x, at.y + 0.3, at.z, 8, 0.3, 0.2, 0.3, 0.0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.5, at.z, 8, 0.4, 0.3, 0.4, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0F, 0.7F);
    }

    @SubscribeEvent
    public static void onArrow(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractArrow arrow)) return;
        if (!firebird(arrow.getWeaponItem())) return;
        FIREBIRD_ARROWS.add(arrow);
        PHOENIX_ARROWS.add(arrow);     // every Firebird arrow bursts into fire (a fully drawn one bigger)
    }

    // a phoenix arrow lands: it bursts into fire
    @SubscribeEvent
    public static void onImpact(net.neoforged.neoforge.event.entity.ProjectileImpactEvent event) {
        if (!(event.getProjectile() instanceof AbstractArrow arrow) || !PHOENIX_ARROWS.remove(arrow) || !(arrow.level() instanceof ServerLevel level)) return;
        net.minecraft.world.entity.player.Player owner = arrow.getOwner() instanceof net.minecraft.world.entity.player.Player p ? p : null;
        boolean full = arrow.isCritArrow();
        blaze(level, event.getRayTraceResult().getLocation(), full ? ARROW_BURST : ARROW_BURST * 0.7, full ? BURST_DAMAGE : BURST_DAMAGE * 0.6F, owner, false);
    }

    // the sword: a full-strength hit sends out a flame wave
    @SubscribeEvent
    public static void onAttack(net.neoforged.neoforge.event.entity.player.AttackEntityEvent event) {
        net.minecraft.world.entity.player.Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || !firebird(player.getMainHandItem()) || player.getMainHandItem().is(Items.BOW)) return;
        if (player.getAttackStrengthScale(0.5F) < 0.7F) return;
        long now = level.getGameTime();
        Long ready = WAVE_READY.get(player.getUUID());
        if (ready != null && now < ready) return;
        WAVE_READY.put(player.getUUID(), now + WAVE_COOLDOWN);
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        net.minecraft.world.phys.Vec3 flat = new net.minecraft.world.phys.Vec3(look.x, 0.0, look.z);
        if (flat.lengthSqr() < 1.0E-4) return;
        WAVES.add(new Wave(level, player.position().add(0.0, 1.0, 0.0), flat.normalize(), player));
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.9F, 0.8F);
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        // arrows: embers behind every Firebird arrow; a phoenix arrow flies on wings of flame
        if (!FIREBIRD_ARROWS.isEmpty()) {
            FIREBIRD_ARROWS.removeIf(a -> a.isRemoved() || a.getDeltaMovement().lengthSqr() < 0.01);
            for (AbstractArrow arrow : FIREBIRD_ARROWS) {
                if (arrow.level() != level) continue;
                level.sendParticles(ParticleTypes.FLAME, arrow.getX(), arrow.getY(), arrow.getZ(), 1, 0.02, 0.02, 0.02, 0.005);
                if (!PHOENIX_ARROWS.contains(arrow) || !arrow.isCritArrow()) continue;     // wings: fully drawn ones
                net.minecraft.world.phys.Vec3 v = arrow.getDeltaMovement().normalize();
                net.minecraft.world.phys.Vec3 side = v.cross(new net.minecraft.world.phys.Vec3(0, 1, 0));
                if (side.lengthSqr() < 1.0E-4) side = new net.minecraft.world.phys.Vec3(1, 0, 0);
                side = side.normalize();
                float beat = 0.35F + 0.25F * net.minecraft.util.Mth.sin(arrow.tickCount * 1.3F);
                var wings = new com.alexh.capitalism.network.ParticleBatchPacket.Broadcast(level);
                for (int s = -1; s <= 1; s += 2) {
                    for (int k = 1; k <= 3; k++) {
                        net.minecraft.world.phys.Vec3 at = arrow.position().add(side.scale(s * beat * k)).subtract(v.scale(0.15 * k)).add(0, 0.08 * k * beat, 0);
                        wings.add(k == 3 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, at.x, at.y, at.z);
                    }
                }
                wings.send();
                level.sendParticles(ParticleTypes.LAVA, arrow.getX(), arrow.getY(), arrow.getZ(), 0, 0, 0, 0, 0);
            }
        }
        // flame waves: a block further each tick, a crescent of fire, burning what it passes through
        for (java.util.Iterator<Wave> it = WAVES.iterator(); it.hasNext(); ) {
            Wave w = it.next();
            if (w.level != level) continue;
            w.step++;
            double d = w.step * 1.0;
            net.minecraft.world.phys.Vec3 mid = w.from.add(w.dir.scale(d));
            net.minecraft.world.phys.Vec3 side = new net.minecraft.world.phys.Vec3(-w.dir.z, 0.0, w.dir.x);
            for (int i = -6; i <= 6; i++) {
                double f = i / 6.0;
                net.minecraft.world.phys.Vec3 p = mid.add(side.scale(f * 1.6)).subtract(w.dir.scale(f * f * 0.8)).add(0, -0.3 + 0.25 * Math.cos(f * 1.5), 0);
                level.sendParticles(Math.abs(i) > 4 ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, p.x, p.y, p.z, 1, 0.03, 0.08, 0.03, 0.01);
            }
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(mid, mid).inflate(1.6, 1.2, 1.6))) {
                if (!target(e, w.owner) || !w.hit.add(e)) continue;
                e.igniteForSeconds(FIRE_SECONDS);
                e.hurtServer(level, level.damageSources().playerAttack(w.owner), WAVE_DAMAGE);
            }
            if (d >= WAVE_LENGTH) it.remove();
        }
        // kills crumbling to ash (a tick after dying, once their drops are out)
        for (java.util.Iterator<LivingEntity> it = CRUMBLING.iterator(); it.hasNext(); ) {
            LivingEntity e = it.next();
            if (e.level() != level) continue;
            it.remove();
            crumble(level, e);
        }
    }

    // the body's whole shape fills with falling grey ash, smoke rises, embers pop; then it's gone (players stay: only
    // the ash)
    static void crumble(ServerLevel level, LivingEntity e) {
        var dust = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST, net.minecraft.world.level.block.Blocks.CONCRETE_POWDER.gray().defaultBlockState());
        var dark = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST, net.minecraft.world.level.block.Blocks.CONCRETE_POWDER.black().defaultBlockState());
        double w = e.getBbWidth() * 0.5, h = e.getBbHeight();
        int n = (int) Math.min(160, 50 + 60 * w * 2 * h);
        // (the ash in one packet per player, not one packet per speck)
        var ash = new com.alexh.capitalism.network.ParticleBatchPacket.Broadcast(level);
        for (int i = 0; i < n; i++) {
            double x = e.getX() + (level.getRandom().nextDouble() * 2 - 1) * w;
            double y = e.getY() + level.getRandom().nextDouble() * h;
            double z = e.getZ() + (level.getRandom().nextDouble() * 2 - 1) * w;
            ash.add(i % 3 == 0 ? dark : dust, x, y, z);
        }
        ash.send();
        level.sendParticles(ParticleTypes.ASH, e.getX(), e.getY() + h * 0.5, e.getZ(), 60, w, h * 0.4, w, 0.0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + h * 0.6, e.getZ(), 10, w * 0.6, h * 0.3, w * 0.6, 0.02);
        level.sendParticles(ParticleTypes.LAVA, e.getX(), e.getY() + h * 0.4, e.getZ(), 5, w * 0.5, h * 0.2, w * 0.5, 0.0);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.8F, 0.6F);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 1.0F, 0.6F);
        if (!(e instanceof net.minecraft.world.entity.player.Player)) e.discard();
    }

    @SubscribeEvent
    public static void onKill(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !firebird(event.getSource().getWeaponItem())) return;
        CRUMBLING.add(dead);
        net.minecraft.world.entity.player.Player owner = event.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player p ? p : null;
        blaze(level, dead.position().add(0.0, 0.2, 0.0), KILL_BURST, BURST_DAMAGE, owner, true);
    }

    // (client tooltips) "Skin: Firebird"
    public static @Nullable Component tooltip(ItemStack stack) {
        Skin skin = skin(stack);
        if (skin == null) return null;
        if (stack.is(ModItems.SKIN_KIT.get())) return null;
        Component base = Component.translatable(stack.getItem().getDescriptionId());
        return Component.literal("A ").withStyle(ChatFormatting.GRAY).append(base.copy().withStyle(ChatFormatting.WHITE))
            .append(Component.literal(" with the ").withStyle(ChatFormatting.GRAY))
            .append(Component.literal(skin.label).withStyle(s -> s.withColor(skin.color)))
            .append(Component.literal(" skin: everything else the same").withStyle(ChatFormatting.GRAY));
    }
}
