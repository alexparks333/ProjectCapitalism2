package com.alexh.capitalism.town;

import java.util.List;

// The Whisperer's "pieces of advice" (Town.md): for 3 gold nuggets he tells you one of these, in his own voice. Never the same
// one twice in a row. Riddles about Molten Socket gems (Sockets.md), and vague, ominous hints about the world (never
// naming anything secret: no islands, ferries, cards or bosses by name). Hints, never plain answers,
// no numbers. More kinds get added over time. Both sides use this list (the menu syncs which one).
public final class WhispererAdvice {

    public static final long PRICE_NUGGETS = 3;   // 3 gold nuggets

    public static final List<String> TIPS = List.of(
        // (not a gem: where Grandpa Phoenix hides, Cases.md)
        "Under the boards where the boats sleep, an old man counts keys instead of sheep.",
        "The strongest beasts sometimes drop a little molten heart. A smith who knows your gear can set it.",
        "Sink the sea-blue stone into a blade, and every foe you fell teaches you a little more.",
        "A miner who carries the sea-blue stone learns something from every rock he breaks.",
        "Red dust in a blade's heart... the arm forgets how to tire between swings.",
        "The red dust hums in whatever holds it. Feet hurry. Picks hurry.",
        "Wear the merchant's green against your skin, and the town folk soften their prices.",
        "A green-eyed blade has a nose for the rarest spoils.",
        "Green in the pick, and now and then the ore gives up something... denser.",
        "White stone from the Nether makes a lucky strike land like a falling anvil.",
        "Stone gives way quicker to a pick that remembers the Nether.",
        "The ocean's shard wakes a blade up the moment it goes under the waves.",
        "Miners who dig beneath the water swear by a shard of the sea.",
        "Wear the sea, and the sea carries you.",
        "A helm that listens to the deep dark hears the monsters breathing behind the walls.",
        "Bone remembers the arrow. Wear it, and arrows forget you a little.",
        "A butcher's blade with bone in its heart always finds the best cut.",
        "A blade with winter inside... sometimes the cold stays in the wound.",
        "Carry winter on your back and the sun can't find you. Neither can the warmth.",
        "A tool with fire in its heart never walks into the dark alone.",
        "Fire in an axe, and the forest comes down already burnt.",
        "Wear the Nether's fire and frost forgets your name. The desert won't.",
        "The purple shard sips from every life your blade ends, and shares a little with you.",
        "Wrap yourself in purple crystal, and even the hardest blow barely moves you.",
        "Strike with a sparkling blade, and your quarry can't hide in any shadow.",
        "The sorrow of the Nether bites hardest at the Nether's own children.",
        "Slime in your boots, and the ground forgives every fall.",
        "An old charm sewn into your armor... the river starts handing you its rarest fish.",
        "A diamond edge doesn't just fell a tree. It does the carpenter's work too.",
        "Old flint in an axe leaves wounds that keep on weeping.",
        // vague whispers about the world: hints that there's more out there, never what or where
        "Being friends with neighboring villages sparks new adventure.",
        "A good neighbor remembers every favor. Some remember them for a very long time.",
        "The horizon is not as empty as it looks.",
        "Not every road is made of stone. Some float.",
        "The more hands you help, the more doors you'll find open.",
        "Some friendships are counted. Keep counting.",
        "There are places you cannot walk to. You have to be invited.",
        "The sea keeps secrets. The patient learn a few of them.",
        "Something old sleeps where the water is deepest. It does not like to be woken.",
        "What lies beneath the sand is not always sand.",
        "Fountains are for wishing. Some are for listening.",
        "Every town has a basement. Not every basement has stairs.",
        "The bravest names are remembered. Somewhere, someone is keeping score.",
        "Shadows on a wall can be anything. Until someone puts a name to them.",
        "A trade done well today is a door opened tomorrow.",
        "Collectors are strange folk. They pay most for what can't be found twice.",
        "Luck favors those who keep their pockets full and their eyes open.",
        "Old men under old floors know more than they say.",
        "Some things only bite when the moon turns red.",
        "The sky is not the only thing that changes with the seasons.",
        "When the whole town pulls together, the world gets a little bigger.",
        "Kindness travels. It usually comes back carrying something.",
        "Follow the gulls far enough and you'll stop recognizing the shore.",
        "Paper can be worth more than gold, if the right face is printed on it.",
        "Not every ship that docks is for everyone. Not yet.",
        "If you hear music where no one's playing, keep walking toward it.",
        "Everything worth having is a little hidden. That's how you know it's worth having.",
        "The fish you've never seen are swimming somewhere you've never been.",
        "Some promises take three hundred tries to keep.",
        "Ask the right person the right thing, and the world rearranges itself."
    );

    private WhispererAdvice() {
    }
}
