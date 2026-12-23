package com.alexh.capitalism.core;

import com.alexh.capitalism.Capitalism;
import com.alexh.capitalism.network.DietSyncPacket;
import com.alexh.capitalism.network.DrinkWaterPacket;
import com.alexh.capitalism.network.TreasureSightPacket;
import com.alexh.capitalism.network.DiscoverySyncPacket;
import com.alexh.capitalism.guide.ClientDiscoveries;
import com.alexh.capitalism.network.EnderLeapPacket;
import com.alexh.capitalism.player.MealEffects;
import com.alexh.capitalism.network.JobSyncPacket;
import com.alexh.capitalism.network.PickJobPacket;
import com.alexh.capitalism.network.OpenApprenticeNamePacket;
import com.alexh.capitalism.network.RenameApprenticePacket;
import com.alexh.capitalism.enchanter.Apprentice;
import com.alexh.capitalism.occupation.JobCommands;
import com.alexh.capitalism.occupation.ClientJobData;
import com.alexh.capitalism.network.QuietHealthPacket;
import com.alexh.capitalism.network.ThirstSyncPacket;
import com.alexh.capitalism.network.WellbeingSyncPacket;
import com.alexh.capitalism.player.ClientWellnessData;
import com.alexh.capitalism.player.ClientThirstData;
import com.alexh.capitalism.player.WaterDrinking;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@EventBusSubscriber(modid = Capitalism.MODID)
public class ModSetupEvents {

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        final var registrar = event.registrar(Capitalism.MODID);
        registrar.playToClient(
            DietSyncPacket.TYPE,
            DietSyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                ClientWellnessData.diet = packet.values();
                ClientWellnessData.meals = packet.meals();
                ClientWellnessData.mealsNeeded = packet.mealsNeeded();
            })
        );
        registrar.playToClient(
            WellbeingSyncPacket.TYPE,
            WellbeingSyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                ClientWellnessData.wellbeing = packet.score();
                ClientWellnessData.wellbeingBuffAt = packet.buffAt();
                ClientWellnessData.wellbeingMax = packet.max();
                ClientWellnessData.wellbeingDebuffAt = packet.debuffAt();
                ClientWellnessData.wellbeingMin = packet.min();
                ClientWellnessData.neglect = packet.neglect();
                ClientWellnessData.bodyHeat = packet.bodyHeat();
                ClientWellnessData.heatReasons = packet.heatReasons();
                ClientWellnessData.grace = packet.grace();
                ClientWellnessData.raw = packet.raw();
                ClientWellnessData.effective = packet.effective();
                ClientWellnessData.pending = packet.pending();
                ClientWellnessData.healthMod = packet.healthMod();
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.ParticleBatchPacket.TYPE,
            com.alexh.capitalism.network.ParticleBatchPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.BossFxClient.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.TrailBatchPacket.TYPE,
            com.alexh.capitalism.network.TrailBatchPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.BossFxClient.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.CalendarYearPacket.TYPE,
            com.alexh.capitalism.network.CalendarYearPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.calendar.Calendar.yearBase = packet.yearBase())
        );
        registrar.playToClient(
            com.alexh.capitalism.network.CardWaitersPacket.TYPE,
            com.alexh.capitalism.network.CardWaitersPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.CardWaitIcon.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.CardTableWaitPacket.TYPE,
            com.alexh.capitalism.network.CardTableWaitPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.CardTableWaitScreen.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.LookHintPacket.TYPE,
            com.alexh.capitalism.network.LookHintPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.LookHintHud.receive(packet))
        );
        registrar.playToClient(
            QuietHealthPacket.TYPE,
            QuietHealthPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                // lower health before vanilla does, so it doesn't look like a hit
                if (context.player().getHealth() > packet.health()) context.player().setHealth(packet.health());
            })
        );
        registrar.playToClient(
            JobSyncPacket.TYPE,
            JobSyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                ClientJobData.jobs = packet.jobs();
                ClientJobData.essentialSlots = packet.essentialSlots();
                ClientJobData.funSlots = packet.funSlots();
                ClientJobData.changing = packet.changing();
            })
        );
        registrar.playToServer(
            PickJobPacket.TYPE,
            PickJobPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) JobCommands.togglePicked(player, packet.job());
            })
        );
        registrar.playToServer(
            DrinkWaterPacket.TYPE,
            DrinkWaterPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) WaterDrinking.drinkFromSource(player);
            })
        );
        registrar.playToServer(
            com.alexh.capitalism.network.NameDataCenterPacket.TYPE,
            com.alexh.capitalism.network.NameDataCenterPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) com.alexh.capitalism.datacenter.DataCenters.rename(player, packet.name());
            })
        );
        registrar.playToServer(
            com.alexh.capitalism.network.RenamePetPacket.TYPE,
            com.alexh.capitalism.network.RenamePetPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) com.alexh.capitalism.pets.Pets.rename(player, packet.entityId(), packet.name());
            })
        );
        registrar.playToServer(
            com.alexh.capitalism.network.PetHatPacket.TYPE,
            com.alexh.capitalism.network.PetHatPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.pets.Pets.wearHat(player, packet.entityId(), com.alexh.capitalism.designer.Hat.byIndex(packet.hat()));
                }
            })
        );
        registrar.playToServer(
            com.alexh.capitalism.network.PetActionPacket.TYPE,
            com.alexh.capitalism.network.PetActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) com.alexh.capitalism.pets.Pets.action(player, packet.entityId(), packet.action());
            })
        );
        registrar.playToServer(
            EnderLeapPacket.TYPE,
            EnderLeapPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) MealEffects.enderLeap(player);
            })
        );
        registrar.playToClient(
            DiscoverySyncPacket.TYPE,
            DiscoverySyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> ClientDiscoveries.apply(packet.items(), packet.replace()))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.BloodMoonPacket.TYPE,
            com.alexh.capitalism.network.BloodMoonPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.BloodMoonClient.set(packet.active()))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.AltarVisionPacket.TYPE,
            com.alexh.capitalism.network.AltarVisionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.BloodMoonClient.vision(packet.ticks()))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.DayNoticePacket.TYPE,
            com.alexh.capitalism.network.DayNoticePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.DayNoticeHud.show(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.BossChartPacket.TYPE,
            com.alexh.capitalism.network.BossChartPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.BossChartRenderer.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.DraftStatePacket.TYPE,
            com.alexh.capitalism.network.DraftStatePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                ClientJobData.draftLine = new String[] {packet.essentialLine(), packet.funLine()};
                ClientJobData.draftLocked = new boolean[] {packet.essentialLocked(), packet.funLocked()};
                com.alexh.capitalism.client.ClientRules.gameStarted = packet.started();
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.OpenJobPickPacket.TYPE,
            com.alexh.capitalism.network.OpenJobPickPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(com.alexh.capitalism.client.JobPickScreen::open)
        );
        registrar.playToClient(
            com.alexh.capitalism.network.DeathTaxPopupPacket.TYPE,
            com.alexh.capitalism.network.DeathTaxPopupPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(com.alexh.capitalism.client.PurgatoryHud::showBig)
        );
        registrar.playToClient(
            com.alexh.capitalism.network.RulesPacket.TYPE,
            com.alexh.capitalism.network.RulesPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                com.alexh.capitalism.client.ClientRules.rules = java.util.List.copyOf(packet.rules());
                com.alexh.capitalism.client.ClientRules.deathTaxPercent = packet.deathTaxPercent();
                com.alexh.capitalism.client.ClientRules.deathTaxCap = packet.deathTaxCap();
            })
        );
        registrar.playToClient(
            TreasureSightPacket.TYPE,
            TreasureSightPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.TreasureSightClient.apply(packet.chests()))
        );
        registrar.playToClient(
            OpenApprenticeNamePacket.TYPE,
            OpenApprenticeNamePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.ApprenticeNameScreen.open(packet.entityId(), packet.name()))
        );
        registrar.playToServer(
            RenameApprenticePacket.TYPE,
            RenameApprenticePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player
                    && player.level().getEntity(packet.entityId()) instanceof Apprentice apprentice) {
                    apprentice.rename(player, packet.name());
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.AdminPanelPacket.TYPE,
            com.alexh.capitalism.network.AdminPanelPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.AdminPanelScreen.receive(packet))
        );
        registrar.playToServer(
            com.alexh.capitalism.network.AdminSetPacket.TYPE,
            com.alexh.capitalism.network.AdminSetPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) AdminPanel.handle(player, packet.keys(), packet.values());
            })
        );
        // voice chat over the game connection (phone/VoiceTunnel): on the network thread, so voice never waits for a tick
        final var voice = event.registrar(Capitalism.MODID).executesOn(net.neoforged.neoforge.network.registration.HandlerThread.NETWORK);
        voice.playToServer(
            com.alexh.capitalism.network.VoiceUpPacket.TYPE,
            com.alexh.capitalism.network.VoiceUpPacket.STREAM_CODEC,
            (packet, context) -> {
                if (context.player() instanceof ServerPlayer player) com.alexh.capitalism.phone.VoiceTunnel.fromClient(player, packet.data());
            }
        );
        voice.playToClient(
            com.alexh.capitalism.network.VoiceDownPacket.TYPE,
            com.alexh.capitalism.network.VoiceDownPacket.STREAM_CODEC,
            (packet, context) -> com.alexh.capitalism.phone.VoiceTunnel.fromServer(packet.data())
        );
        // the Order Board (OrderBoard.md): OrderBoardBlock.handle checks they're at a board
        registrar.playToServer(
            com.alexh.capitalism.network.OrderBoardActionPacket.TYPE,
            com.alexh.capitalism.network.OrderBoardActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.orders.OrderBoardBlock.handle(player, packet.index());
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.OrderBoardPacket.TYPE,
            com.alexh.capitalism.network.OrderBoardPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.OrderBoardScreen.receive(packet))
        );
        // Friendsville's Friendly Mart (Friendsville.md): IslandMart.handle checks they're near Daisy
        registrar.playToServer(
            com.alexh.capitalism.network.MartActionPacket.TYPE,
            com.alexh.capitalism.network.MartActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.friendsville.IslandMart.handle(player, packet.index(), packet.day());
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.MartPacket.TYPE,
            com.alexh.capitalism.network.MartPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.MartScreen.receive(packet))
        );
        // the Lucky Shell's slot machines (Friendsville.md): SlotMachine.spin checks they're at one
        registrar.playToServer(
            com.alexh.capitalism.network.SlotActionPacket.TYPE,
            com.alexh.capitalism.network.SlotActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.friendsville.SlotMachine.spin(player, packet.bet());
                }
            })
        );
        // the Lucky Shell's roulette tables (Friendsville.md): Roulette.spin checks they're at one
        registrar.playToClient(
            com.alexh.capitalism.network.RoulettePacket.TYPE,
            com.alexh.capitalism.network.RoulettePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.RouletteScreen.receive(packet))
        );
        registrar.playToServer(
            com.alexh.capitalism.network.RouletteActionPacket.TYPE,
            com.alexh.capitalism.network.RouletteActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.friendsville.Roulette.act(player, packet);
                }
            })
        );
        // the card table (cards/CardGame): what happened, to the screen; what the player did, to the server
        registrar.playToClient(
            com.alexh.capitalism.network.CardGamePacket.TYPE,
            com.alexh.capitalism.network.CardGamePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.CardGameScreen.receive(packet))
        );
        registrar.playToServer(
            com.alexh.capitalism.network.CardPackRipPacket.TYPE,
            com.alexh.capitalism.network.CardPackRipPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) com.alexh.capitalism.cards.CardItems.rip(player, packet.offhand());
            })
        );
        registrar.playToServer(
            com.alexh.capitalism.network.CardGameActionPacket.TYPE,
            com.alexh.capitalism.network.CardGameActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) com.alexh.capitalism.cards.CardGame.act(player, packet);
            })
        );
        // a player's card collection (cards/CardCollection): its screen
        registrar.playToClient(
            com.alexh.capitalism.network.CardCollectionPacket.TYPE,
            com.alexh.capitalism.network.CardCollectionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.CardCollectionScreen.receive(packet))
        );
        // a booster pack opened (cards/CardItems.Pack): the pack-opening screen
        registrar.playToClient(
            com.alexh.capitalism.network.CardPackPacket.TYPE,
            com.alexh.capitalism.network.CardPackPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.PackScreen.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.SlotPacket.TYPE,
            com.alexh.capitalism.network.SlotPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.SlotScreen.receive(packet))
        );
        // the Ol' Mayor's story and trunk (OlMayor.md): only near him / his trunk (OlMayorQuest.handle checks)
        registrar.playToServer(
            com.alexh.capitalism.network.OlMayorActionPacket.TYPE,
            com.alexh.capitalism.network.OlMayorActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.town.OlMayorQuest.handle(player, packet.action(), packet.index());
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.OlMayorPacket.TYPE,
            com.alexh.capitalism.network.OlMayorPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.OlMayorScreen.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.OlMayorTrunkPacket.TYPE,
            com.alexh.capitalism.network.OlMayorTrunkPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.OlMayorTrunkScreen.receive(packet))
        );
        // Grandpa Phoenix's Boot Camp and keys, and his crates (Cases.md): PhoenixQuest.handle checks he's near
        registrar.playToServer(
            com.alexh.capitalism.network.PhoenixActionPacket.TYPE,
            com.alexh.capitalism.network.PhoenixActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.cases.PhoenixQuest.handle(player, packet.action(), packet.index(), packet.counts());
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.PhoenixPacket.TYPE,
            com.alexh.capitalism.network.PhoenixPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.PhoenixScreen.receive(packet))
        );
        registrar.playToServer(
            com.alexh.capitalism.network.CaseActionPacket.TYPE,
            com.alexh.capitalism.network.CaseActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.cases.Crates.handle(player, packet.action(), packet.kind());
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.CasePacket.TYPE,
            com.alexh.capitalism.network.CasePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.CaseScreen.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.CaseSpinPacket.TYPE,
            com.alexh.capitalism.network.CaseSpinPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.CaseScreen.spin(packet))
        );
        registrar.playToServer(
            com.alexh.capitalism.network.SharkBitePacket.TYPE,
            com.alexh.capitalism.network.SharkBitePacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player && player.getVehicle() instanceof com.alexh.capitalism.friendsville.MegalodonPup pup) pup.bite(player);
            })
        );
        registrar.playToServer(
            com.alexh.capitalism.network.CodCannonPacket.TYPE,
            com.alexh.capitalism.network.CodCannonPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (packet.action() == com.alexh.capitalism.network.CodCannonPacket.FIRE) com.alexh.capitalism.town.OlMayorItems.CodCannon.fire(player);
                    else if (packet.action() == com.alexh.capitalism.network.CodCannonPacket.RELOAD) com.alexh.capitalism.town.OlMayorItems.CodCannon.startReload(player);
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.EarTrumpetPacket.TYPE,
            com.alexh.capitalism.network.EarTrumpetPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.EarTrumpetClient.receive(packet))
        );
        // the phone's E-Wallet (DataCenters.md)
        registrar.playToClient(
            com.alexh.capitalism.network.EWalletSyncPacket.TYPE,
            com.alexh.capitalism.network.EWalletSyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.ClientPhoneData.receive(packet))
        );
        // the phone's market tabs: Bitcoin and AI (DataCenters.md > Markets)
        registrar.playToClient(
            com.alexh.capitalism.network.MarketSyncPacket.TYPE,
            com.alexh.capitalism.network.MarketSyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.ClientPhoneData.receive(packet))
        );
        // the phone (Phone.md)
        registrar.playToServer(
            com.alexh.capitalism.network.PhoneActionPacket.TYPE,
            com.alexh.capitalism.network.PhoneActionPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.alexh.capitalism.phone.Phone.handle(player, packet.action(), packet.target(), packet.text());
                }
            })
        );
        registrar.playToClient(
            com.alexh.capitalism.network.PhoneSyncPacket.TYPE,
            com.alexh.capitalism.network.PhoneSyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.ClientPhoneData.receive(packet))
        );
        registrar.playToClient(
            com.alexh.capitalism.network.PhoneThreadPacket.TYPE,
            com.alexh.capitalism.network.PhoneThreadPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> com.alexh.capitalism.client.ClientPhoneData.receive(packet))
        );
        registrar.playToClient(
            ThirstSyncPacket.TYPE,
            ThirstSyncPacket.STREAM_CODEC,
            (packet, context) -> context.enqueueWork(() -> {
                ClientThirstData.thirst = packet.thirst();
                ClientThirstData.goldThirst = packet.goldThirst();
                ClientThirstData.goldFood = packet.goldFood();
                ClientThirstData.purity = packet.purity();
                ClientThirstData.thirstCap = packet.thirstCap();
                ClientThirstData.foodCap = packet.foodCap();
                context.player().getFoodData().setFoodLevel(packet.food());
            })
        );
    }
}
