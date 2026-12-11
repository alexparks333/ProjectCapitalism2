package com.alexh.capitalism.core;

import java.util.List;
import java.util.Map;

// Version 10 of the Banker's list (Economy.md > The Banker; added by CapitalismConfig.upgradeBankPrices): the rare
// things from Grandpa Phoenix's crates, the Traveling Merchant and the Ol' Mayor's trunk sell for real money.
//  - Grandpa Phoenix (Cases.md): his Rare Specials 120 gold (the Karambit, the Butterfly Knife, Phoenix Wings; the
//    Firebird Sword and Bow pay what the Karambit does: BankerEvents.priceOf), the Headwrap 60, a Skin Kit 10, the
//    Grenade Recipe 15. Kept so that, on average, a crate still pays LESS at the bank than its key costs at the
//    biggest discount (keys must never print money; the Phoenix's Stash is the tightest).
//  - The Traveling Merchant's own things (Town.md): about half his price (he sells one of each a visit, for 0.7x his
//    price at the very least: the bank stays under that). Return To Fear and the Phoenix Feather go up to half too.
//  - The Ol' Mayor's trunk (OlMayor.md): his things cost Raw Cod and there's no limit, so each pays 0.2 gold per cod it
//    cost (about 5x what the cod itself sells for): fishing cod for his things and selling them makes at most ~28 gold
//    an hour with Old Faithful, ~56 from the Shrimp Boat, the top of the 25-60 an hour everything else pays.
public final class BankPricesV10 {

    private BankPricesV10() {
    }

    public static final List<String> ADDED = List.of(
        // Grandpa Phoenix's crate-only things
        "capitalism:karambit=1080", "capitalism:butterfly_knife=1080", "capitalism:phoenix_wings=1080",
        "capitalism:phoenix_headwrap=540", "capitalism:skin_kit=90", "capitalism:grenade_recipe=135",
        // only from the Traveling Merchant (his price in brackets)
        "capitalism:pirate_hat=1350",            // (400 gold; also a rare find in a Sunken Chest)
        "capitalism:feeding_hat=900",            // (200)
        "capitalism:wizards_hat=675",            // (150)
        "capitalism:welders_mask=540",           // (125)
        "capitalism:chefs_hat=450", "capitalism:farmers_hat=450", "capitalism:travelers_pipe=450",   // (100 each)
        "capitalism:travelers_snow_globe=360",   // (80)
        "capitalism:travelers_lantern=225",      // (50)
        "capitalism:hand_warmer=180",            // (40)
        // the Ol' Mayor's trunk: 0.2 gold a cod (1.8 nuggets)
        "capitalism:ear_trumpet=270",            // 150 cod
        "capitalism:daylight_lantern=216",       // 120 cod
        "capitalism:cod_cannon=178",             // 99 cod
        "capitalism:mayoral_blessing=173",       // 96 cod
        "capitalism:founders_spectacles=135",    // 75 cod
        "capitalism:founders_hat=81",            // 45 cod
        "capitalism:rocking_chair=58",           // 32 cod
        "capitalism:old_faithful=18");           // 10 cod

    // lines still at version 7's price go up to half the Traveling Merchant's (Return To Fear 120 gold, the Phoenix Feather 150)
    public static final Map<String, String> CHANGES = Map.of(
        "capitalism:return_to_fear=405", "capitalism:return_to_fear=540",
        "capitalism:phoenix_feather=540", "capitalism:phoenix_feather=675");
}
