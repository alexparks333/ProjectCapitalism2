package com.alexh.capitalism.cards;

import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

// Friendsville's trading cards (Friendsville.md > The Card Shop): Shellby sells booster packs at the Card Shop, you
// rip them open (client/PackScreen) and every card goes into your inventory as its own item (CardItems). They're
// played in the card game (CardGame; Friendsville.md > The Card Game).
// Every card costs Nether to play (its orb, top right). Its kind says what it is: a Unit fights (its attack and HP in
// the badges at the bottom of its art); a Passive Unit never attacks but helps; an Item does something to the board
// when it's played; a Spell (none in the Base Set yet) the same. Its ability's name and words are its move (what it
// does is CardGame's switch on the card: keep the words matching).
// Each card is Common, Uncommon, Rare or Epic (CardRarity: its colour), a pack's odds rolling on that (CardSet.roll).
// Their faces are drawn by tools/make_cards.ps1 (keep the ids, kinds and rarities in step), their words written on in
// game (client/CardArt). New cards go at the END (their numbers are their order).
public enum TradingCard {
    //      id, name, kind, nether, attack, hearts (an item: the turns it lasts), ability, what it does, flavour
    ZOMBIE("zombie", "Zombie", Kind.HOSTILE, 2, 2, 3, "Groaning Grab", "Guard: enemies must attack it first.", "It just wants a hug. And your brains."),
    HUSK("husk", "Husk", Kind.HOSTILE, 2, 2, 3, "Sun-Baked Bite", "A unit it attacks loses 1 attack.", "Born in the desert. Never once burnt by the sun."),
    DROWNED("drowned", "Drowned", Kind.HOSTILE, 3, 3, 3, "Trident Toss", "When played: 1 damage to a random enemy.", "The sea gave it a trident. It never gives it back."),
    SKELETON("skeleton", "Skeleton", Kind.HOSTILE, 2, 2, 2, "Bone Arrow", "Ranged: takes no damage back when it attacks.", "You hear it rattle long before you see it."),
    STRAY("stray", "Stray", Kind.HOSTILE, 3, 2, 3, "Frost Arrow", "Ranged. A unit it attacks is Frozen: it can't attack next turn.", "Wanders the snow, cold right through to the bone."),
    CREEPER("creeper", "Creeper", Kind.HOSTILE, 3, 3, 2, "Sssss... BOOM", "Death Knell: 2 damage to EVERY unit, yours too.", "That hiss behind you? Don't turn around."),
    SPIDER("spider", "Spider", Kind.HOSTILE, 1, 2, 1, "Wall Pounce", "Quick: can attack the turn it's played.", "Eight eyes, and all of them on you."),
    ENDERMAN("enderman", "Enderman", Kind.HOSTILE, 4, 4, 4, "Blink Strike", "Quick: can attack the turn it's played.", "Whatever you do, don't look it in the eye."),
    SLIME("slime", "Slime", Kind.HOSTILE, 2, 1, 3, "Big Bounce", "Death Knell: a 1/1 Small Slime takes its place.", "Squash one and you've got two more."),
    WITCH("witch", "Witch", Kind.HOSTILE, 4, 3, 4, "Potion Splash", "When played: 1 damage to every enemy unit.", "Her swamp hut always smells like trouble."),
    BLAZE("blaze", "Blaze", Kind.HOSTILE, 4, 3, 3, "Fireball Volley", "Ranged. When played: 1 damage to a random enemy, three times.", "Burns bright in the Nether's fortresses."),
    GHAST("ghast", "Ghast", Kind.HOSTILE, 5, 4, 4, "Fireball", "When played: 4 damage to the enemy player.", "Its cries echo all across the Nether."),
    PIGLIN("piglin", "Piglin", Kind.HOSTILE, 3, 3, 4, "Golden Barter", "When played: draw a card.", "Loves gold more than anything. Anything."),
    PILLAGER("pillager", "Pillager", Kind.HOSTILE, 3, 3, 3, "Crossbow Bolt", "Ranged. When played: destroy a random enemy item.", "Follows its banner wherever it leads."),
    PIG("pig", "Pig", Kind.PASSIVE, 1, 0, 3, "Porkchop", "Passive. Death Knell: heal your player 3 hearts.", "Happiest rolling in the mud."),
    COW("cow", "Cow", Kind.PASSIVE, 1, 0, 4, "Fresh Milk", "Passive. Start of your turn: heal your player 2 hearts.", "Moo."),
    SHEEP("sheep", "Sheep", Kind.PASSIVE, 1, 0, 5, "Wool Wall", "Passive. Guard: enemies must attack it first.", "Comes in sixteen colours."),
    CHICKEN("chicken", "Chicken", Kind.PASSIVE, 1, 0, 2, "Egg Toss", "Passive. Start of your turn: 1 damage to a random enemy.", "Its feathers make the best arrows."),
    IRON_GOLEM("iron_golem", "Iron Golem", Kind.NEUTRAL, 6, 5, 8, "Village Guard", "Guard: enemies must attack it first.", "Gives poppies to children. Throws everyone else."),
    CHEST("chest", "Chest", Kind.BLOCK, 2, 0, 3, "Stash", "+1 unit spot while it stands. When placed: draw a card.", "Put two side by side and it's twice as big."),
    ENDER_CHEST("ender_chest", "Ender Chest", Kind.BLOCK, 3, 0, 3, "Pocket Void", "Start of your turn: draw a card.", "Your things, everywhere at once."),
    SHULKER_BOX("shulker_box", "Shulker Box", Kind.BLOCK, 2, 0, 3, "Pack Up", "+1 unit spot while it stands. Start of your turn: a random unit of yours gets +1 heart.", "Grown in the End, carried everywhere."),
    TNT("tnt", "TNT", Kind.BLOCK, 3, 0, 1, "Lit Fuse", "When its fuse runs out: 3 damage to EVERY unit, yours too.", "Handle with care. Or don't. Your call."),
    CRAFTING_TABLE("crafting_table", "Crafting Table", Kind.BLOCK, 3, 0, 3, "Craft", "Units you play while it stands get +1 attack and +1 heart.", "Every adventure starts on one of these."),
    POTION_OF_HEALING("potion_of_healing", "Potion of Healing", Kind.SPELL, 2, 0, 0, "Healing", "Heal all your units 2 hearts. Drop it on your side.", "Tastes like glistering melon."),
    SPLASH_POTION_OF_HARMING("splash_potion_of_harming", "Splash Harming", Kind.SPELL, 2, 0, 0, "Harming", "3 damage to a unit. Throw it at one.", "Throw it. Don't drink it."),
    POTION_OF_STRENGTH("potion_of_strength", "Potion of Strength", Kind.SPELL, 1, 0, 0, "Strength", "A unit of yours gets +2 attack. Drop it on one.", "Brewed with blaze powder."),
    POTION_OF_SWIFTNESS("potion_of_swiftness", "Potion of Swiftness", Kind.SPELL, 2, 0, 0, "Swiftness", "A unit of yours can attack again this turn, even a new one.", "Sugar rush."),
    // -- the Rares: Minecraft's special versions (a foil frame, a night sky, holographic shine) --
    CHARGED_CREEPER("charged_creeper", "Charged Creeper", Kind.HOSTILE, 5, 3, 3, "Supercharged", "Death Knell: 4 damage to EVERY unit, yours too, and 3 to both players.", "Lightning struck it. Now it's everyone's problem."),
    SPIDER_JOCKEY("spider_jockey", "Spider Jockey", Kind.HOSTILE, 4, 3, 3, "Mounted Volley", "Quick. Ranged. Death Knell: its Spider stays behind.", "A rare sight. A rarer escape."),
    CHICKEN_JOCKEY("chicken_jockey", "Chicken Jockey", Kind.HOSTILE, 2, 2, 1, "Tiny Cavalry", "Quick. Death Knell: its Chicken stays behind.", "The smallest knight on the silliest steed."),
    WITHER_SKELETON("wither_skeleton", "Wither Skeleton", Kind.HOSTILE, 5, 4, 5, "Wither Blade", "A unit it attacks is Withered: 1 damage at the start of each of its turns.", "Its stone sword leaves wounds that never close."),
    EVOKER("evoker", "Evoker", Kind.HOSTILE, 5, 2, 4, "Summon Vexes", "When played: two 1/1 Quick Vexes. Start of your turn: Fangs, 2 damage to a random enemy.", "Mutters spells no villager should know."),
    RAVAGER("ravager", "Ravager", Kind.HOSTILE, 6, 6, 4, "Rampage", "Trample: extra damage hits the player. When played: destroy a random enemy item.", "Raids don't stop at the walls."),
    PIGLIN_BRUTE("piglin_brute", "Piglin Brute", Kind.HOSTILE, 4, 4, 4, "Bastion Rage", "Rage: +1 attack each time it's hurt and lives. Can't be Frozen.", "Gold won't buy you out of this one."),
    ELDER_GUARDIAN("elder_guardian", "Elder Guardian", Kind.HOSTILE, 7, 5, 7, "Mining Fatigue", "Guard. When played: every enemy unit loses 1 attack.", "The ocean monument's ancient keeper."),
    SNOW_GOLEM("snow_golem", "Snow Golem", Kind.NEUTRAL, 2, 1, 3, "Snowball Barrage", "Ranged. A unit it attacks is Frozen.", "Melts in the desert. Worth it anyway."),
    MOOSHROOM("mooshroom", "Mooshroom", Kind.PASSIVE, 2, 0, 5, "Suspicious Stew", "Start of your turn: heal your player 2 and a random unit of yours 2.", "Comes with its own salad."),
    TOTEM_OF_UNDYING("totem_of_undying", "Totem of Undying", Kind.BLOCK, 3, 0, 3, "Undying", "The first unit of yours that would die lives on 1 heart instead, then it breaks.", "Hold it tight. Hold it close."),
    BEACON("beacon", "Beacon", Kind.BLOCK, 5, 0, 4, "Beacon Power", "Your units +1 attack while it stands. Start of your turn: heal your units 2.", "Built from a Nether Star, shining to the sky."),
    RESPAWN_ANCHOR("respawn_anchor", "Respawn Anchor", Kind.BLOCK, 4, 0, 3, "Set Spawn", "When a unit of yours dies: it comes back with 1 heart, then the anchor breaks.", "Charged with glowstone. Don't sleep near it."),
    ENCHANTED_GOLDEN_APPLE("enchanted_golden_apple", "Enchanted Golden Apple", Kind.SPELL, 4, 0, 0, "Notch's Blessing", "A unit of yours gets +3 attack and +3 hearts, and you heal 4.", "Eight gold blocks and a little magic."),
    LINGERING_POISON("lingering_poison", "Lingering Poison", Kind.SPELL, 3, 0, 0, "Poison Cloud", "Every enemy unit is Poisoned: 1 damage at the start of its next 3 turns.", "The cloud hangs around. So does the cough."),
    NETHERITE_SWORD("netherite_sword", "Netherite Sword", Kind.SPELL, 3, 0, 0, "Netherite Edge", "A unit of yours: +3 attack for good, and it can attack past Guards.", "Forged from ancient debris and stubbornness."),
    // -- the Epics: full art (tools/epic_art), a purple and gold frame --
    STEVE("steve", "Steve", Kind.NEUTRAL, 7, 5, 4, "Strip Mine", "Respawns once with 1 heart. When played: destroy every enemy item, and draw a card.", "Punched a tree once. Never stopped."),
    WEEPING_SHRINE("weeping_shrine", "Weeping Shrine", Kind.BLOCK, 6, 0, 4, "Tears of the Mountain", "End of your turn: heal your hero 5 and your units 2. When its time runs out: a flood, 2 damage to every enemy unit.", "Nobody remembers who it mourns."),
    HEROBRINE("herobrine", "Herobrine", Kind.SPELL, 6, 0, 0, "Removed", "Erase an enemy unit: it isn't killed, it's gone. No Death Knell, nothing saves it or brings it back. Then heal your hero its Nether cost.", "He was never removed."),
    ENDER_DRAGON("ender_dragon", "Ender Dragon", Kind.HOSTILE, 10, 7, 9, "Dragon's Breath", "Quick. When played: 3 damage to every enemy unit, and 3 to the enemy player.", "The End was only ever the beginning."),
    BRAWLER("brawler", "Chad-Steve", Kind.NEUTRAL, 6, 3, 8, "Payback", "Guard. Whatever damage he takes, the enemy hero takes too.", "He took the shortcut. Through the wall."),
    // -- tokens: summoned in the game, never in packs (no set, no item) --
    // -- the Secret Rares (SSPs): art cards, numbered past the set (050/049), collected, never played --
    // Base Set Rares added later (Death Knell): they number after the Epics, before the Secret Rares
    PHANTOM("phantom", "Phantom", Kind.HOSTILE, 4, 3, 2, "Night Swoop", "Quick. Death Knell: it drops a Phantom Membrane, heal your player 4.", "Should've slept last night."),
    SKELETON_HORSE("skeleton_horse", "Skeleton Horse", Kind.NEUTRAL, 3, 2, 3, "Skeleton Trap", "Quick. Death Knell: its rider stays behind, a Skeleton joins your side.", "Lightning in a storm. Then four of them."),
    GUARDIAN("guardian", "Guardian", Kind.HOSTILE, 5, 3, 5, "Last Laser", "Guard. Death Knell: every enemy unit loses 1 attack.", "Spikes out. Eye open. Always watching."),
    SCULK_HORROR("sculk_horror", "Sculk Horror", Kind.HOSTILE, 4, 1, 9, "Shriek", "While it's on your side, your units' Death Knells happen twice.", "The deep dark woke up angry."),
    // a Base Set Epic added later (the user's art): numbered after the Rares above, before the Secret Rares
    GUARDIANS_TROVE("guardians_trove", "Guardian's Trove", Kind.HOSTILE, 1, 1, 1, "Hoard", "When played: spend all your Nether left, +1/+1 for each. An enemy unit that attacks it loses 1 attack first, for good.", "The gold was never his. He just never let anyone take it."),
    FIREBALL("fireball", "Fireball", Kind.SPELL, 5, 0, 0, "Burn Through", "8 damage to an enemy unit. What it doesn't need burns on into the unit next to it, then the next, until all 8 is spent.", "It doesn't stop at the first thing it hits."),
    FALLING_DRIPSTONE("falling_dripstone", "Falling Dripstone", Kind.SPELL, 2, 0, 0, "Drop", "Destroy a unit with 3 attack or less.", "Look up."),
    NETHER_SILENCE("nether_silence", "Nether Silence", Kind.SPELL, 3, 0, 0, "Hush", "Silence an enemy unit: its keywords, effects and Death Knell stop working, for good.", "The Nether goes quiet. So does it."),
    PARCHED_COLOSSUS("parched_colossus", "Parched Colossus", Kind.HOSTILE, 10, 13, 13, "Sandstorm", "When played: -1/-1 for each other card in your hand.", "The desert dried it out. It just kept growing."),
    // more Base Set Epics (the user's art, 2026-12-13)
    VOLCANO("volcano", "Volcano", Kind.BLOCK, 6, 0, 2, "Eruption", "End of your turn: 1 damage to every unit, both sides. The start of your third turn: it blows its top, 4 damage to every unit.", "The ground's been grumbling for weeks."),
    HEROBRINES_SHADOW("herobrines_shadow", "Herobrine's Shadow", Kind.SPELL, 4, 0, 0, "Mirror Dark", "Cast a copy of the last spell your opponent cast this game, for free.", "It saw what you did. It can do it too."),
    RAGING_CHARLES("raging_charles", "Raging Charles", Kind.NEUTRAL, 5, 5, 4, "Rampage", "Every time he kills a unit, you get a random spell.", "Nobody knows what set him off. Nobody asks."),
    // the aggro, Ranged and Passive cards (2026-12-13): reach, a Guard-dodger, leaders that lift a kind of unit
    FLINT_AND_STEEL("flint_and_steel", "Flint and Steel", Kind.SPELL, 1, 0, 0, "Spark", "2 damage to the enemy player.", "Small, cheap, and never stops being useful."),
    FOX("fox", "Fox", Kind.NEUTRAL, 2, 2, 1, "Sneak Past", "Sneaky: can attack past Guards.", "In and out before anyone looks up."),
    SHEPHERD("shepherd", "Shepherd", Kind.NEUTRAL, 3, 2, 3, "Tend the Flock", "Your Passive units get +2 hearts, and so do Passive units that join your side while he's here.", "Counts his sheep every night. Still awake."),
    FLETCHER("fletcher", "Fletcher", Kind.NEUTRAL, 3, 1, 3, "Fresh Arrows", "Your Ranged units get +1/+1, and so do Ranged units that join your side while he's here.", "Every arrow fletched by hand. Every one."),
    RAID_CAPTAIN("raid_captain", "Raid Captain", Kind.HOSTILE, 5, 4, 4, "Bad Omen", "Your other units get +1/+1, and so do units that join your side while he's here.", "Where the banner goes, the raid follows."),
    SSP_BURNING_SKULL("ssp_burning_skull", "The Burning Skull", Kind.ART, 0, 0, 0, "", "", "Painted by hand. Set alight by choice."),
    SSP_OVERWORLD_SUNSET("ssp_overworld_sunset", "Overworld Sunset", Kind.ART, 0, 0, 0, "", "", "Every adventure should end with a view like this."),
    SSP_THE_MINER("ssp_the_miner", "The Miner", Kind.ART, 0, 0, 0, "", "", "Before the legends, there was a pickaxe."),
    // -- Set 2, Miner Glory: caves, mining, the newer mobs; card draw at every rarity, end-of-turn effects --
    SILVERFISH("silverfish", "Silverfish", Kind.HOSTILE, 1, 1, 1, "Infest", "Quick. When played: it chews a random enemy item, 1 turn off it.", "Lives in the stone. Hates your pickaxe."),
    BAT("bat", "Bat", Kind.PASSIVE, 1, 0, 1, "Echolocation", "Passive. When played: draw a card.", "Squeaks in the dark, then flaps off for no reason."),
    CAVE_SPIDER("cave_spider", "Cave Spider", Kind.HOSTILE, 2, 1, 2, "Venom Bite", "A unit it attacks is Poisoned: 1 damage at the start of its next 3 turns.", "Smaller, meaner, and it never comes alone."),
    AXOLOTL("axolotl", "Axolotl", Kind.NEUTRAL, 2, 2, 2, "Play Dead", "The first time it would die, it lives on 1 heart instead.", "Cute. Deadly. Mostly cute."),
    GOAT("goat", "Goat", Kind.NEUTRAL, 3, 3, 3, "Ram", "When played: 2 damage to a random enemy unit.", "It saw you on the cliff edge. It's coming."),
    ARMADILLO("armadillo", "Armadillo", Kind.PASSIVE, 2, 0, 6, "Roll Up", "Passive. Guard: enemies must attack it first.", "Its scutes make the best wolf armor."),
    COPPER_GOLEM("copper_golem", "Copper Golem", Kind.NEUTRAL, 3, 2, 4, "Sort the Chests", "End of your turn: if you have 2 or fewer cards in hand, draw one.", "Presses buttons for fun. Turns green for free."),
    GLOW_SQUID("glow_squid", "Glow Squid", Kind.PASSIVE, 1, 0, 3, "Glow Ink", "Passive. End of your turn: heal your player 2 hearts.", "Lights up the deepest caves."),
    HOGLIN("hoglin", "Hoglin", Kind.HOSTILE, 6, 6, 5, "Tusk Charge", "Trample: extra damage hits the player.", "The crimson forest's angriest pork."),
    STRIP_MINE("strip_mine", "Strip Mine", Kind.SPELL, 3, 0, 0, "Dig Deep", "Draw 2 cards.", "Two blocks high, a hundred blocks long."),
    COAL("coal", "Coal", Kind.SPELL, 1, 0, 0, "Fuel Up", "+2 Nether this turn.", "The first ore you ever found."),
    RAW_IRON("raw_iron", "Raw Iron", Kind.SPELL, 2, 0, 0, "Iron Up", "A unit of yours gets +1 attack and +1 heart. Draw a card. Drop it on one.", "Smelt it first. Or don't, and hit things with it."),
    TORCH("torch", "Torch", Kind.BLOCK, 1, 0, 3, "Light the Way", "Your Ranged units +1 attack while it stands.", "Spam them. The mobs hate it."),
    RAIL("rail", "Rail", Kind.BLOCK, 1, 0, 2, "Fast Track", "Units you play while it stands are Quick.", "Where does it go? Only one way to find out."),
    BOGGED("bogged", "Bogged", Kind.HOSTILE, 3, 2, 3, "Poison Arrow", "Ranged. A unit it attacks is Poisoned for 3 turns.", "Grew up in the swamp. Shoots like it."),
    POLAR_BEAR("polar_bear", "Polar Bear", Kind.NEUTRAL, 6, 5, 7, "Mama Bear", "Guard: enemies must attack it first.", "Leave the cubs alone."),
    SMELT("smelt", "Smelt", Kind.SPELL, 2, 0, 0, "Melt Down", "Destroy an enemy item. Draw a card.", "Everything melts eventually."),
    CAVE_IN("cave_in", "Cave-In", Kind.SPELL, 4, 0, 0, "Collapse", "2 damage to EVERY unit, yours too.", "Should've placed supports."),
    FURNACE("furnace", "Furnace", Kind.BLOCK, 3, 0, 3, "Fire It Up", "End of your turn: a random unit of yours gets +1 attack.", "Burns coal, cooks pork, forges heroes."),
    CHEST_MINECART("chest_minecart", "Chest Minecart", Kind.BLOCK, 2, 0, 2, "Loot Cart", "+1 unit spot while it stands. When its time runs out: draw 2 cards.", "At the end of every abandoned mineshaft."),
    ANVIL("anvil", "Anvil", Kind.BLOCK, 3, 0, 2, "Drop It", "When its time runs out it falls: 5 damage to the strongest enemy unit.", "Look up."),
    MOB_SPAWNER("mob_spawner", "Mob Spawner", Kind.BLOCK, 4, 0, 3, "Spawn Wave", "End of your turn: a 1/1 Quick Silverfish.", "Light it up before it's too late."),
    CAMPFIRE("campfire", "Campfire", Kind.BLOCK, 2, 0, 3, "Cozy Fire", "End of your turn: heal your units 1 heart.", "Sit. Roast something. Stay a while."),
    WARDEN("warden", "Warden", Kind.HOSTILE, 8, 7, 9, "Sonic Boom", "When played: 5 damage to the strongest enemy unit, Guard or not.", "Sneak. Whatever you do, sneak."),
    ZOGLIN("zoglin", "Zoglin", Kind.HOSTILE, 7, 7, 6, "Undead Fury", "Rage: +1 attack each time it's hurt and lives. Trample.", "The Overworld got to it. Now it hates everyone."),
    CREAKING("creaking", "Creaking", Kind.HOSTILE, 6, 5, 7, "Heartbound", "Guard. Spells can't hurt it.", "It only moves when you're not looking."),
    SNIFFER("sniffer", "Sniffer", Kind.PASSIVE, 4, 0, 8, "Dig Up", "Passive. End of your turn: draw a card.", "It remembers seeds no one has seen in ages."),
    BREEZE("breeze", "Breeze", Kind.HOSTILE, 5, 4, 3, "Wind Charge", "Quick. When played: blow a random enemy unit back into its owner's hand.", "Bounces off every wall in the trial chambers."),
    LUCKY_FIND("lucky_find", "Lucky Find", Kind.SPELL, 4, 0, 0, "Fortune III", "Draw 3 cards.", "Three diamonds from one ore. Lucky."),
    DIAMONDS("diamonds", "Diamonds!", Kind.SPELL, 6, 0, 0, "Diamonds!", "Draw 3 cards and heal your hero 3 hearts.", "...found on level eleven, of course."),
    EFFICIENCY_PICKAXE("efficiency_pickaxe", "Efficiency Pickaxe", Kind.SPELL, 3, 0, 0, "Efficiency V", "A unit of yours gets +2 attack and Trample: extra damage hits the player. Drop it on one.", "Mines faster than you can think."),
    TRIAL_SPAWNER("trial_spawner", "Trial Spawner", Kind.BLOCK, 5, 0, 3, "Trial Wave", "End of your turn: two 1/1 Quick Silverfish.", "Beat the trial. Get the key. Do it again."),
    HEAVY_CORE("heavy_core", "Heavy Core", Kind.BLOCK, 4, 0, 3, "Mace Core", "Your units +1 attack while it stands. When its time runs out: 3 damage to every enemy unit.", "Heavy enough to fall right through the world."),
    MAGMA_CUBE("magma_cube", "Magma Cube", Kind.HOSTILE, 5, 4, 4, "Split", "Death Knell: it splits into two 1/1 Small Magma Cubes.", "Bounces higher than a slime. Burns hotter too."),
    ALLAY("allay", "Allay", Kind.PASSIVE, 2, 0, 4, "Fetch", "Passive. Death Knell: draw 2 cards. It brings you what it found.", "Give it a cookie... no wait, an item."),
    CREAKING_HEART("creaking_heart", "Creaking Heart", Kind.BLOCK, 4, 0, 3, "Heartbeat", "Start of your turn: heal a unit of yours 2. When its time runs out: a 3/3 Creaking joins your side.", "Break it and its Creaking crumbles."),
    // Miner Glory's Epics (the user's art: tools/epic_art/)
    THE_WITHER("the_wither", "The Wither", Kind.HOSTILE, 6, 3, 3, "Triple Skull", "When played: 3 damage to 3 different random enemy units.", "Three heads. Three grudges. One very bad day."),
    PIGBAT("pigbat", "Pigbat", Kind.NEUTRAL, 2, 2, 1, "Gold Rush", "Death Knell: +2 Nether this turn.", "Half bat, half piglin, all about the gold."),
    OLD_CREEPER("old_creeper", "Old Creeper", Kind.HOSTILE, 6, 1, 8, "Deadly Touch", "Deadly: any unit it hits, or that hits it up close, dies.", "It never explodes. It doesn't need to."),
    MOUNTAIN_GOAT("mountain_goat", "Mountain Goat", Kind.PASSIVE, 4, 0, 9, "Snowy Peaks", "Passive. End of your turn: heal your player 3 and draw a card.", "Too fluffy to fall. Too stubborn to move."),
    BRING_THE_NIGHT("bring_the_night", "Bring the Night", Kind.SPELL, 6, 0, 0, "Nightfall", "Fill your empty unit spots with random Hostile Commons from the Base Set.", "The sun goes down. They all come out."),
    GENTLE_ENDERMAN("gentle_enderman", "Gentle Enderman", Kind.NEUTRAL, 3, 1, 3, "A Gift", "When played: draw a card. End of your turn: draw a card.", "It only took the block to give it back."),
    SWORD_IN_THE_STONE("sword_in_the_stone", "Sword in the Stone", Kind.BLOCK, 5, 0, 3, "Worthy", "While it stands, your units' When played happens twice.", "Only the worthy can pull it. Everyone tries anyway."),
    HOME_SWEET_HOME("home_sweet_home", "Home Sweet Home", Kind.BLOCK, 3, 0, 3, "Fireside", "Your Passive units get +4 attack and can attack while it stands.", "Even the sheep will fight for this place."),
    UNBROKEN_OAK("unbroken_oak", "Unbroken Oak", Kind.NEUTRAL, 8, 5, 10, "Deep Roots", "Guard. Can't be targeted by spells.", "Every axe that tried it is still stuck in it."),
    ZOMBIFIED_PIGLIN("zombified_piglin", "Zombified Piglin", Kind.NEUTRAL, 7, 8, 4, "Angry Horde", "Anything that attacks it takes 2 damage first.", "Hit one and they all remember."),
    SCULK_SHRIEKER("sculk_shrieker", "Sculk Shrieker", Kind.BLOCK, 3, 0, 2, "Shriek", "End of your turn: Silence a random enemy unit.", "Something deep down hears it too."),
    PLAGUE_VILLAGER("plague_villager", "Plague Villager", Kind.HOSTILE, 9, 7, 7, "Outbreak", "When played: destroy every unit with 2 attack or less, yours too.", "Nobody remembers who sneezed first."),
    LOST_MINER("lost_miner", "The Lost Miner", Kind.NEUTRAL, 7, 2, 2, "Which Way?", "When played: look at the top 3 cards of your deck. Play one for free, draw one, discard one.", "He's been down here since Tuesday. Which Tuesday, he isn't sure."),
    ENDLESS_MINECART("endless_minecart", "Endless Minecart", Kind.BLOCK, 5, 0, 3, "All Aboard", "The start of each of your turns: it brings 3 random units. Keep one in your hand.", "It's never stopped. Nobody remembers starting it."),
    LIGHTNING_STRIKE("lightning_strike", "Lightning Strike", Kind.SPELL, 2, 0, 0, "Thunderbolt", "3 damage to an enemy unit or the enemy player.", "Never stand under a tree in a storm."),
    ZOMBIE_HORSE("zombie_horse", "Zombie Horse", Kind.HOSTILE, 5, 5, 4, "Dead Gallop", "Trample: extra damage hits the player.", "It doesn't stop. It doesn't need to."),
    FARMER("farmer", "Farmer", Kind.NEUTRAL, 3, 2, 3, "Harvest", "When a Passive unit of yours dies: draw a card.", "Nothing goes to waste on his farm."),
    BELL("bell", "Bell", Kind.BLOCK, 5, 0, 2, "Ring the Bell", "End of your turn: +1 attack for each unit you have, spread at random over your fighters.", "When it rings, the whole village comes running."),
    // Miner Glory's Secret Rares (art cards, numbered past the set, collected, never played)
    SSP_END_AWAITS("ssp_end_awaits", "The End Awaits", Kind.ART, 0, 0, 0, "", "", "One sword. One dragon. One way home."),
    SSP_DEEP_LIGHT("ssp_deep_light", "Into the Deep", Kind.ART, 0, 0, 0, "", "", "Look up. The light is further than you think."),
    SSP_NOTE_BLOCK("ssp_note_block", "Note Block Kid", Kind.ART, 0, 0, 0, "", "", "Hits every note. Misses every social cue."),
    // Set 3, End Stone: tech and meta (stealing, recycling, tutoring, paying life for cards, Death Knells)
    ENDERMITE("endermite", "Endermite", Kind.HOSTILE, 1, 1, 2, "Nibble", "When played: a random enemy unit loses 1 attack.", "Pops out of ender pearls. Nobody asked."),
    DRUNK_CREEPER("drunk_creeper", "Drunk Creeper", Kind.HOSTILE, 3, 3, 3, "Hic... BOOM", "Death Knell: 3 damage to a random unit, either side. It's drunk.", "Had one too many Potions of Swiftness."),
    SHULKER("shulker", "Shulker", Kind.HOSTILE, 2, 1, 4, "Shell Up", "Guard: enemies must attack it first.", "Peek-a-boo. You're floating now."),
    VOID_WALKER("void_walker", "Void Walker", Kind.HOSTILE, 2, 2, 2, "Into the Void", "Death Knell: draw a card.", "It walked off the edge of the End. It came back."),
    LOST_VILLAGER("lost_villager", "Lost Villager", Kind.PASSIVE, 1, 0, 4, "Hmm?", "Passive. Death Knell: heal your player 4 hearts.", "Took a wrong turn at the End Portal."),
    SCRAPPER("scrapper", "Scrapper", Kind.NEUTRAL, 4, 3, 4, "Scrap It", "When played: destroy one of your items to get +2 attack and +2 hearts.", "One man's junk is another man's armor."),
    POTION_OF_LEAPING("potion_of_leaping", "Potion of Leaping", Kind.SPELL, 1, 0, 0, "Leap", "A unit of yours that's asleep can attack now (Quick). Drop it on one.", "Jump first. Think later."),
    CHORUS_FRUIT("chorus_fruit", "Chorus Fruit", Kind.SPELL, 1, 0, 0, "Teleport", "Return a unit of yours to your hand, to play it again. Drop it on one.", "Eat it and you're... somewhere else."),
    ENDER_PEARL("ender_pearl", "Ender Pearl", Kind.SPELL, 3, 0, 0, "Pearl Toss", "Draw 2 cards. Your player takes 2 damage.", "Fall damage not included. Wait, it is."),
    EYE_OF_ENDER("eye_of_ender", "Eye of Ender", Kind.SPELL, 2, 0, 0, "Seek", "Draw a card. If you have fewer cards in hand than the enemy, draw another.", "It always knows where to go. Unlike you."),
    SPLASH_REGENERATION("splash_regeneration", "Splash Potion of Regeneration", Kind.SPELL, 3, 0, 0, "Regen Splash", "Heal all your units 3 hearts.", "Made with a ghast's tear. Worth it."),
    GOLDEN_CARROT_FEAST("golden_carrot_feast", "Golden Carrot Feast", Kind.SPELL, 4, 0, 0, "Feast", "Heal your player 12 hearts.", "The best food in the game. Fight me."),
    END_ROD("end_rod", "End Rod", Kind.BLOCK, 1, 0, 3, "Light Up", "Units you play while it stands get +1 heart.", "A torch, but fancy."),
    PURPUR_PILLAR("purpur_pillar", "Purpur Pillar", Kind.BLOCK, 2, 0, 3, "Shore Up", "Start of your turn: your weakest unit gets +1 heart.", "End City architecture. Very purple."),
    PILLAGER_SCOUT("pillager_scout", "Pillager Scout", Kind.HOSTILE, 3, 2, 3, "Sabotage", "When played: destroy a random enemy item.", "Scouts ahead. Breaks things."),
    SHULKER_SENTRY("shulker_sentry", "Shulker Sentry", Kind.HOSTILE, 5, 3, 6, "Sentry Bullet", "Guard. Death Knell: Freeze a random enemy unit.", "Guards the End City loot. Forever."),
    COPYCAT("copycat", "Copycat", Kind.NEUTRAL, 4, 1, 1, "Mirror Image", "When played: copies the attack and hearts of a random enemy unit.", "The Illusioner's favourite trick."),
    TSUNAMI("tsunami", "Tsunami", Kind.SPELL, 5, 0, 0, "Big Wave", "3 damage to EVERY unit, yours too.", "Somebody broke the ocean monument."),
    MILK_BUCKET("milk_bucket", "Milk Bucket", Kind.SPELL, 2, 0, 0, "Cleanse", "Clear Poison, Wither and Frozen from your units, and heal them 2 hearts.", "Cures everything. Even good things."),
    LEVITATION("levitation", "Levitation", Kind.SPELL, 2, 0, 0, "Float Away", "Freeze an enemy unit and draw a card. Drop it on one.", "Up, up, and... uh oh."),
    ELYTRA("elytra", "Elytra", Kind.SPELL, 2, 0, 0, "Take Flight", "A unit of yours gets +2 attack and can attack now (Quick). Drop it on one.", "Found in an End Ship. Lost in a lava lake."),
    END_CRYSTAL("end_crystal", "End Crystal", Kind.BLOCK, 3, 0, 3, "Crystal Heal", "Start of your turn: heal your player 3 hearts.", "The dragon's favourite. Don't punch it."),
    BED("bed", "Bed", Kind.BLOCK, 3, 0, 3, "Bedtime", "While it stands, enemy units enter asleep, even Quick ones.", "Sleep in the End and find out."),
    PIGLIN_THIEF("piglin_thief", "Piglin Thief", Kind.HOSTILE, 3, 2, 3, "Five Finger Discount", "When played: your player takes 2, and you steal a random enemy item that costs 3 or less.", "If it's gold, it's his. If it's not, it's still his."),
    VAMPIRE_BAT("vampire_bat", "Vampire Bat", Kind.HOSTILE, 4, 3, 3, "Lifesteal", "Lifesteal: the damage it deals heals your player.", "Bats don't drink blood in Minecraft. This one does."),
    WANDERING_TRADER("wandering_trader", "Wandering Trader", Kind.NEUTRAL, 4, 2, 4, "Fair Trade", "When played: swap a random card in your hand with a random one in the enemy's hand.", "Only sells sand and flowers. Somehow rich."),
    MAD_BREWER("mad_brewer", "Mad Brewer", Kind.NEUTRAL, 5, 3, 5, "Secret Recipe", "When played: a random spell from your deck goes into your hand.", "Brews what you need. Charges what you can't afford."),
    DRAGON_EGG("dragon_egg", "Dragon Egg", Kind.BLOCK, 4, 0, 3, "Hatch", "When its time runs out: it hatches a random unit that costs 5 or more.", "Nobody knows what's inside. Not even the dragon."),
    VOID("void", "Void", Kind.SPELL, 6, 0, 0, "Fall Into the Void", "Destroy EVERY unit with 3 or less attack, yours too.", "Below the End there's nothing. Everything falls."),
    DRAGONS_BREATH("dragons_breath", "Dragon's Breath", Kind.SPELL, 6, 0, 0, "Breath Cloud", "4 damage to an enemy unit, and 2 to the units beside it. Drop it on one.", "Bottled. Still angry."),
    ENDERMITE_SWARM("endermite_swarm", "Endermite Swarm", Kind.SPELL, 4, 0, 0, "Swarm", "Three 1/1 Quick Endermites join your side.", "Throw enough pearls and this happens."),
    ENDER_CHEST_HEIST("ender_chest_heist", "Ender Chest Heist", Kind.SPELL, 3, 0, 0, "Heist", "Your player takes 3. Draw a card from your deck AND one from the enemy's deck.", "Every Ender Chest is connected. Every single one."),
    UNDYING_CAPTAIN("undying_captain", "Undying Captain", Kind.HOSTILE, 6, 5, 5, "Never Dies", "Death Knell: it goes back to your hand.", "Raid after raid. He always comes back."),
    LLAMA_CARAVAN("llama_caravan", "Llama Caravan", Kind.NEUTRAL, 6, 3, 5, "Spit", "Guard. When played: two 1/2 Small Llama Caravans join. End of your turn: each Llama spits 2 damage at a random enemy unit.", "They carry the trader's stuff. They don't like the trader."),
    SKELETON_TRAP("skeleton_trap", "Skeleton Trap", Kind.SPELL, 7, 0, 0, "Lightning Strike", "3 damage to the enemy player. Then Skeleton Horses and Skeletons fill your empty unit spots (up to 4). They're Quick.", "Never ride the horse that shows up in a thunderstorm."),
    BUSY_BEE("busy_bee", "Busy Bee", Kind.PASSIVE, 3, 0, 5, "Pollinate", "Passive. End of your turn: heal your units 2 and your player 2. Death Knell: its sting does 4 damage to a random enemy unit.", "Painted on a sunny afternoon. Still buzzing."),
    NIGHT_RUNNER("night_runner", "Night Runner", Kind.HOSTILE, 6, 1, 1, "Run!", "Quick. When played: two Creepers chase it onto your side. They're Quick too.", "He isn't running from them. He's leading them."),
    END_CITY_LOOTER("end_city_looter", "End City Looter", Kind.HOSTILE, 4, 3, 3, "Loot Run", "When played: a random item from your deck goes into your hand.", "Shulker boxes, elytra, diamond gear. He takes it all."),
    CHORUS_PLANT("chorus_plant", "Chorus Plant", Kind.BLOCK, 4, 0, 3, "Grow", "Start of your turn: draw a card. When its time runs out: 2 Chorus Fruits go into your hand.", "It grows in every direction at once."),
    GRAVITY_FLIP("gravity_flip", "Gravity Flip", Kind.SPELL, 4, 0, 0, "Upside Down", "Every unit swaps its attack and hearts, yours too. A unit with 0 attack falls and dies.", "In the End, down is a suggestion."),
    EXILE("exile", "Exile to the End", Kind.SPELL, 5, 0, 0, "Banish", "Destroy an enemy unit. Its owner draws a card. Drop it on one.", "One way ticket. No return portal."),
    ECHO_SHARD("echo_shard", "Echo Shard", Kind.SPELL, 3, 0, 0, "Echo", "Copy a random card from the enemy's hand into yours.", "It remembers what it heard."),
    ENDER_SNATCH("ender_snatch", "Ender Snatch", Kind.SPELL, 7, 0, 0, "Taken", "Take control of an enemy unit: it moves to your side (asleep this turn). Drop it on one.", "Never look it in the eyes."),
    CURSED_TOME("cursed_tome", "Cursed Tome", Kind.BLOCK, 4, 0, 3, "Dark Pages", "Start of your turn: Wither a random enemy unit and draw a card.", "Nobody remembers writing it. It remembers all of them."),
    TRAPPED_CHEST("trapped_chest", "Trapped Chest", Kind.HOSTILE, 7, 2, 3, "Gulp", "When played: it eats an enemy unit and gains its stats. When it dies, they get that unit back; after 3 of your turns it's swallowed for good.", "Looks just like the other one. That's the point."),
    MACE_SLAM("mace_slam", "Mace Slam", Kind.SPELL, 4, 0, 0, "Smash", "Destroy an enemy unit with 5 attack or less.", "The higher you jump, the harder it lands."),
    ALPHA_WOLF("alpha_wolf", "Alpha Wolf", Kind.NEUTRAL, 6, 5, 4, "Pack Howl", "Quick. When played: your other units get +1 attack.", "Where it goes, the pack follows."),
    ALEX("alex", "Alex", Kind.NEUTRAL, 8, 6, 7, "Prepared", "When played: draw 2 cards.", "Steve's not the only one who came prepared."),
    GHAST_MOTHER("ghast_mother", "Ghast Mother", Kind.HOSTILE, 9, 4, 10, "Burning Tears", "Flying: only Ranged units can attack her, and they deal double damage. End of your turn: 2 damage to a random enemy unit.", "Every tear's a fireball. She cries a lot."),
    WARDENS_HEARTBEAT("wardens_heartbeat", "Warden's Heartbeat", Kind.SPELL, 6, 0, 0, "It Hears You", "Only if your opponent played 2 or more cards last turn: destroy their strongest unit.", "Too much noise. It's coming."),
    KILLER_BUNNY("killer_bunny", "Killer Bunny", Kind.HOSTILE, 3, 4, 2, "Vicious Hop", "Trample: extra damage hits the player.", "Cute. Fluffy. Absolutely lethal."),
    BREEDING("breeding", "Breeding", Kind.SPELL, 2, 0, 0, "Love Hearts", "Copy a Passive unit of yours: a fresh one joins your side. Drop it on one.", "Two wheat and a little patience."),
    ILLUSIONER("illusioner", "Illusioner", Kind.HOSTILE, 5, 3, 4, "Mirror Image", "Ranged. When played: two 2/1 Small Illusioners join your side, Ranged too.", "Which one is real? Yes."),
    HAWKEYE_WITHER("hawkeye_wither", "Hawkeye Wither", Kind.HOSTILE, 6, 5, 5, "Wither Arrow", "Ranged. When played: 3 damage to the strongest enemy unit, and it's Withered. Whatever he attacks is Withered too.", "He never misses. The wound never closes."),
    SSP_TECHNOBLADE("ssp_technoblade", "Technoblade Never Dies", Kind.ART, 0, 0, 0, "", "", "Long live the King."),
    SSP_CHICKEN_KING("ssp_chicken_king", "The Chicken King", Kind.ART, 0, 0, 0, "", "", "All hail. Bawk."),
    SSP_STREET_JOCKEY("ssp_street_jockey", "Street Art Jockey", Kind.ART, 0, 0, 0, "", "", "Found on a wall in Friendsville. Nobody saw who painted it."),
    // End Stone's Ultra Rare (an art card: one pack in 1000)
    TIME_FORGOTTEN("time_forgotten", "Time Forgotten", Kind.ART, 0, 0, 0, "", "", "Even diamond doesn't last forever."),
    VEX("vex", "Vex", Kind.HOSTILE, 1, 1, 1, "Phase Strike", "Quick. Summoned by an Evoker.", "Flies through walls. And through you.");

    public enum Kind {
        HOSTILE("Hostile Unit", 0xFF6FA24A),
        PASSIVE("Passive Unit", 0xFF52A8D8),
        NEUTRAL("Neutral Unit", 0xFFD8A640),
        BLOCK("Item", 0xFFBF7E44),
        SPELL("Spell", 0xFFA060D8),
        // a Secret Rare: art to collect, never played
        ART("Art Card", 0xFFFF70C8);

        public final String label;
        public final int color;

        Kind(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    public final String id;
    public final String title;
    public final Kind kind;
    // the Nether it costs to play
    public final int cost;
    // a unit's attack and hearts (0 and 0 for spells; an item: 0, and the turns it lasts: turns())
    public final int power;
    public final int hp;
    public final String move;
    public final String moveText;
    public final String flavor;

    TradingCard(String id, String title, Kind kind, int cost, int power, int hp, String move, String moveText, String flavor) {
        this.id = id;
        this.title = title;
        this.kind = kind;
        this.cost = cost;
        this.power = power;
        this.hp = hp;
        this.move = move;
        this.moveText = moveText;
        this.flavor = flavor;
    }

    // goes on the board (a unit, passive or not)
    public boolean isUnit() {
        return this.kind != Kind.BLOCK && this.kind != Kind.SPELL && this.kind != Kind.ART;
    }

    // a Secret Rare's art card: collected, never played (not in a deck)
    public boolean isArt() {
        return this.kind == Kind.ART;
    }

    // never attacks
    public boolean isPassive() {
        return this.kind == Kind.PASSIVE;
    }

    public boolean isItem() {
        return this.kind == Kind.BLOCK;
    }

    public boolean isSpell() {
        return this.kind == Kind.SPELL;
    }

    // an item: how many of your turns it lasts on the board
    public int turns() {
        return this.isItem() ? this.hp : 0;
    }

    // the Base Set's 54: 19 Common, 9 Uncommon, 18 Rare, 8 Epic; and past them its 3 Secret Rares
    public CardRarity rarity() {
        return switch (this) {
            case WITCH, BLAZE, GHAST, ENDERMAN, PIGLIN, IRON_GOLEM, ENDER_CHEST, SHULKER_BOX, POTION_OF_SWIFTNESS, SHEPHERD -> CardRarity.UNCOMMON;
            case SPIDER_JOCKEY, CHICKEN_JOCKEY, WITHER_SKELETON, EVOKER, RAVAGER, PIGLIN_BRUTE, ELDER_GUARDIAN, SNOW_GOLEM, MOOSHROOM,
                 TOTEM_OF_UNDYING, BEACON, RESPAWN_ANCHOR, ENCHANTED_GOLDEN_APPLE, LINGERING_POISON, NETHERITE_SWORD, PHANTOM, SKELETON_HORSE, GUARDIAN,
                 FALLING_DRIPSTONE, NETHER_SILENCE, PARCHED_COLOSSUS, FLETCHER -> CardRarity.RARE;
            case STEVE, WEEPING_SHRINE, HEROBRINE, ENDER_DRAGON, BRAWLER, CHARGED_CREEPER, SCULK_HORROR, GUARDIANS_TROVE, FIREBALL,
                 THE_WITHER, PIGBAT, OLD_CREEPER, MOUNTAIN_GOAT, BRING_THE_NIGHT, GENTLE_ENDERMAN, SWORD_IN_THE_STONE, HOME_SWEET_HOME, UNBROKEN_OAK,
                 VOLCANO, HEROBRINES_SHADOW, RAGING_CHARLES, LOST_MINER, ENDLESS_MINECART, RAID_CAPTAIN -> CardRarity.EPIC;
            case SSP_BURNING_SKULL, SSP_OVERWORLD_SUNSET, SSP_THE_MINER,
                 SSP_END_AWAITS, SSP_DEEP_LIGHT, SSP_NOTE_BLOCK -> CardRarity.SECRET;
            // Miner Glory: 14 Common, 9 Uncommon, 13 Rare, 9 Epic
            case BOGGED, POLAR_BEAR, SMELT, CAVE_IN, FURNACE, CHEST_MINECART, ANVIL, MOB_SPAWNER, CAMPFIRE, LIGHTNING_STRIKE, ZOMBIE_HORSE, FARMER -> CardRarity.UNCOMMON;
            case WARDEN, ZOGLIN, CREAKING, SNIFFER, BREEZE, LUCKY_FIND, DIAMONDS, EFFICIENCY_PICKAXE, TRIAL_SPAWNER, HEAVY_CORE,
                 MAGMA_CUBE, ALLAY, CREAKING_HEART, ZOMBIFIED_PIGLIN, SCULK_SHRIEKER, PLAGUE_VILLAGER, BELL -> CardRarity.RARE;
            // End Stone: 14 Common, 9 Uncommon, 14 Rare, 9 Epic
            case PILLAGER_SCOUT, SHULKER_SENTRY, COPYCAT, TSUNAMI, MILK_BUCKET, LEVITATION, ELYTRA, END_CRYSTAL, BED, BREEDING -> CardRarity.UNCOMMON;
            case PIGLIN_THIEF, VAMPIRE_BAT, WANDERING_TRADER, MAD_BREWER, DRAGON_EGG, VOID, DRAGONS_BREATH, ENDERMITE_SWARM, ENDER_CHEST_HEIST, ILLUSIONER -> CardRarity.RARE;
            case UNDYING_CAPTAIN, LLAMA_CARAVAN, SKELETON_TRAP, BUSY_BEE, NIGHT_RUNNER, ENDER_SNATCH, CURSED_TOME, TRAPPED_CHEST, GHAST_MOTHER, WARDENS_HEARTBEAT, HAWKEYE_WITHER -> CardRarity.EPIC;
            case END_CITY_LOOTER, CHORUS_PLANT, GRAVITY_FLIP, EXILE, ECHO_SHARD, MACE_SLAM, ALPHA_WOLF, ALEX -> CardRarity.RARE;
            case SSP_TECHNOBLADE, SSP_CHICKEN_KING, SSP_STREET_JOCKEY -> CardRarity.SECRET;
            case TIME_FORGOTTEN -> CardRarity.ULTRA;
            default -> CardRarity.COMMON;
        };
    }

    // summoned in a game, never in a pack: no set, no item
    public boolean isToken() {
        return this == VEX;
    }

    public CardSet set() {
        if (this.isToken()) return null;
        if (this.ordinal() >= ENDERMITE.ordinal()) return CardSet.END_STONE;
        return this.ordinal() >= SILVERFISH.ordinal() ? CardSet.MINER_GLORY : CardSet.BASE;
    }

    // its number in its set, "006/049" (a Secret Rare past the end: "050/049"; a token: "TOKEN")
    public String number() {
        if (this.set() == null) return "TOKEN";
        List<TradingCard> in = this.set().cards();
        int main = 0;
        for (TradingCard c : in) if (!c.rarity().pastSet()) main++;
        int at = 0;
        for (TradingCard c : in) {
            if (c.rarity().pastSet() == this.rarity().pastSet()) at++;
            if (c == this) break;
        }
        return String.format("%03d/%03d", this.rarity().pastSet() ? main + at : at, main);
    }

    public static TradingCard byId(String id) {
        for (TradingCard c : values()) if (c.id.equals(id)) return c;
        return null;
    }

    // ── sets and packs ──

    public enum CardSet {
        BASE("base", "Base Set", 4),
        // Set 2 (Friendsville.md > Miner Glory)
        MINER_GLORY("miner_glory", "Miner Glory", 4),
        // Set 3 (Friendsville.md > End Stone)
        END_STONE("end_stone", "End Stone", 4);

        public final String id;
        public final String title;
        // cards in one of its packs
        public final int perPack;

        CardSet(String id, String title, int perPack) {
            this.id = id;
            this.title = title;
            this.perPack = perPack;
        }

        public List<TradingCard> cards() {
            List<TradingCard> out = new ArrayList<>();
            for (TradingCard c : TradingCard.values()) if (c.set() == this) out.add(c);
            return out;
        }

        // Each slot's odds: Common, Uncommon, Rare, Epic, Secret Rare, Ultra Rare (CardRarity's order; each slot a little
        // better than the one before; only the last can be a Secret Rare (1%) or an Ultra Rare (0.1%, one pack in 1000):
        // in a set with none of them, their share is a Rare)
        private static final float[][] SLOTS = {
            {0.70F, 0.30F, 0, 0, 0, 0},
            {0.55F, 0.35F, 0.095F, 0.005F, 0, 0},
            {0.38F, 0.40F, 0.21F, 0.01F, 0, 0},
            {0.149F, 0.40F, 0.40F, 0.04F, 0.01F, 0.001F},
        };

        private boolean has(CardRarity r) {
            for (TradingCard c : this.cards()) if (c.rarity() == r) return true;
            return false;
        }

        // a slot's odds for this set (no Secret or Ultra Rares: their share goes to Rare)
        private float[] slotOdds(int i) {
            float[] odds = SLOTS[Math.min(i, SLOTS.length - 1)].clone();
            for (CardRarity r : new CardRarity[]{CardRarity.SECRET, CardRarity.ULTRA}) {
                if (this.has(r)) continue;
                odds[CardRarity.RARE.ordinal()] += odds[r.ordinal()];
                odds[r.ordinal()] = 0;
            }
            return odds;
        }

        // the pack screen's pull rates (client/PackScreen), worked out from SLOTS: for each rarity (by CardRarity's
        // order), the chance a pack of this set has at least one
        public double[] packOdds() {
            double[] out = new double[CardRarity.values().length];
            for (int r = 0; r < out.length; r++) {
                double none = 1;
                for (int i = 0; i < this.perPack; i++) none *= 1 - this.slotOdds(i)[r];
                out[r] = 1 - none;
            }
            return out;
        }

        // odds from index `from` up made luck times as likely, taken from the ones below it (in proportion); nothing
        // ever goes past 100% in all
        public static float[] lucky(float[] odds, float luck, int from) {
            if (luck == 1) return odds;
            float[] out = odds.clone();
            float low = 0, high = 0;
            for (int i = 0; i < out.length; i++) if (i < from) low += out[i]; else high += out[i];
            float boosted = Math.min(high * luck, low + high);
            if (high <= 0 || low <= 0) return out;
            float k = boosted / high, lowK = (low + high - boosted) / low;
            for (int i = 0; i < out.length; i++) out[i] *= i < from ? lowK : k;
            return out;
        }

        private static CardRarity pick(float[] odds, RandomSource random) {
            float r = random.nextFloat();
            for (int i = 0; i < odds.length; i++) {
                if (r < odds[i]) return CardRarity.values()[i];
                r -= odds[i];
            }
            return CardRarity.COMMON;
        }

        // One pack's cards, in slot order (they're revealed in order: the last slot's the "hit"), no card twice in a
        // pack. Four to a pack, each slot by SLOTS: 1 Common or Uncommon; 2 up to Epic (0.5%); 3 up to Epic (1%); 4 anything (Epic 4%, Secret Rare 1%).
        public List<TradingCard> roll(RandomSource random) {
            return this.roll(random, 1);
        }

        // luck > 1 (the Lucky Card book, CardItems.luck): every Rare-or-better rarity luck times as likely in each slot
        public List<TradingCard> roll(RandomSource random, float luck) {
            List<CardRarity> slots = new ArrayList<>();
            for (int i = 0; i < this.perPack; i++) slots.add(pick(lucky(this.slotOdds(i), luck, CardRarity.RARE.ordinal()), random));
            List<TradingCard> out = new ArrayList<>();
            for (CardRarity want : slots) {
                List<TradingCard> pool = new ArrayList<>();
                for (TradingCard c : this.cards()) if (c.rarity() == want && !out.contains(c)) pool.add(c);
                // (none of that rarity left: the nearest rarity below it that has one)
                for (int r = want.ordinal() - 1; pool.isEmpty() && r >= 0; r--)
                    for (TradingCard c : this.cards()) if (c.rarity().ordinal() == r && !out.contains(c)) pool.add(c);
                if (!pool.isEmpty()) out.add(pool.get(random.nextInt(pool.size())));
            }
            return out;
        }
    }
}
