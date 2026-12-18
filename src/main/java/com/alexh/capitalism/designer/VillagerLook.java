package com.alexh.capitalism.designer;

import com.alexh.capitalism.core.ModAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.villager.Villager;
import org.jspecify.annotations.Nullable;

import java.util.List;

// The Gender Hat's looks (Designer.md > The Gender Hat): put on a villager, she becomes one of these, for good, and
// gets one of its names. Only her look and her name change: her job, trades and everything else stay. Each look is an
// overlay over the villager (client/VillagerLookLayer; textures/entity/villager_look/<id>.png, drawn by
// tools/make_villager_looks.ps1). The villager saves which by its place here (ModAttachments.VILLAGER_LOOK, synced to
// everyone who sees her): new looks go at the END.
public enum VillagerLook {
    CHURCH_LADY("church_lady", Hair.BOB, "Church Lady", "Church Lady Brenda", "Sister Gloria", "Church Lady Dolores", "Deaconess Patty", "Church Lady Bernice"),
    CRACKHEAD_CAROL("crackhead_carol", Hair.LONG, "Crackhead", "Crackhead Carol", "Twitchy Tina", "Crackhead Debbie", "Sketchy Shirley", "Jittery Janet"),
    KAREN("karen", Hair.BOB, "Karen", "Karen", "Linda (Manager, Please)", "Karen the Second", "Sharon", "Karen With a K"),
    CAT_LADY("cat_lady", Hair.BUN, "Cat Lady", "Doris and Her 14 Cats", "Cat Lady Mildred", "Whiskers Wanda", "Crazy Cat Connie", "Agatha Meowington"),
    GYM_GIRL("gym_girl", Hair.PONYTAIL, "Gym Girl", "Kayla (Leg Day)", "Brooke the Lifter", "Protein Paige", "Gym Girl Madison", "Squat Queen Tasha"),
    GRANDMA("grandma", Hair.BUN, "Grandma", "Nana Ruth", "Granny Edna", "Grandma Mabel", "Meemaw June", "Nana Pearl"),
    GOTH("goth", Hair.LONG, "Goth", "Raven", "Morticia", "Lilith", "Ebony Darkness", "Midnight"),
    VALLEY_GIRL("valley_girl", Hair.LONG, "Valley Girl", "Tiffany", "Becky (Like, Totally)", "Brittani With an I", "Chelsea", "Kimberly"),
    HIPPIE("hippie", Hair.LONG, "Hippie", "Sunshine", "Meadow", "Moonbeam", "Rainbow", "Willow Peacefield"),
    BIKER_BABE("biker_babe", Hair.LONG, "Biker", "Roxanne", "Jolene", "Rusty Rhonda", "Harley Hannah", "Big Barb"),
    SOCCER_MOM("soccer_mom", Hair.BOB, "Soccer Mom", "Stacy (Orange Slices)", "Jen the Team Mom", "Minivan Melissa", "Soccer Mom Amy", "Heather"),
    WITCHY_AUNT("witchy_aunt", Hair.BUN, "Witchy Aunt", "Aunt Esmeralda", "Sage", "Auntie Crystal", "Aunt Moonflower", "Wanda the Wise"),
    COWGIRL("cowgirl", Hair.LONG, "Cowgirl", "Daisy Mae", "Dolly", "Rodeo Ruby", "Lasso Lucy", "Annie Oakley Jr."),
    LUNCH_LADY("lunch_lady", Hair.BUN, "Lunch Lady", "Lunch Lady Bertha", "Gladys (No Seconds)", "Sloppy Joe Doreen", "Hairnet Helga", "Lunch Lady Myrtle"),
    INFLUENCER("influencer", Hair.LONG, "Influencer", "Brittany (Link in Bio)", "Madison", "Kaylee Content", "Influencer Ava", "Sponsored Sienna"),
    TRAILER_PARK_QUEEN("trailer_park_queen", Hair.BOB, "Trailer Park Queen", "Darlene", "Crystal", "Tammy Lynn", "Bobbie Jo", "Charlene"),
    NUN("nun", Hair.LONG, "Nun", "Sister Agnes", "Sister Mary Margaret", "Sister Bernadette", "Mother Superior", "Sister Act"),
    LIBRARIAN("librarian", Hair.BUN, "Librarian", "Marian the Librarian", "Prudence (Shhh)", "Miss Dewey Decimal", "Overdue Ophelia", "Edith"),
    FORTUNE_TELLER("fortune_teller", Hair.LONG, "Fortune Teller", "Madame Zelda", "Mystic Mirabel", "Madame Esmé", "Crystal Ball Carlotta", "Psychic Sylvia"),
    PIRATE_WENCH("pirate_wench", Hair.LONG, "Pirate", "Scurvy Sue", "One-Eyed Nell", "Captain Grog Gretchen", "Bilge Rat Bess", "Saltwater Sal"),
    // the rarest (1 hat in RICH_WIFE_ODDS): she wants a Gold Ingot a day for her Loyalty, or she leaves (RichWife)
    RICH_WIFE("rich_wife", Hair.LONG, "Rich Wife", "Trophy Wife Tiffany", "Gold Digger Gina", "Mrs. Moneybags", "Diamond Delilah", "Cha-Ching Chanel");

    // the Rich Wife comes out of 1 Gender Hat in this many; the rest share the other chances evenly
    public static final int RICH_WIFE_ODDS = 50;

    // her hair, a real shape on her head (client/VillagerLookLayer): what makes her read as a woman at this size. The
    // Nun's LONG is her veil.
    public enum Hair { LONG, BOB, BUN, PONYTAIL }

    public final String id;
    public final Hair hair;
    public final String title;
    public final List<String> names;

    VillagerLook(String id, Hair hair, String title, String... names) {
        this.id = id;
        this.hair = hair;
        this.title = title;
        this.names = List.of(names);
    }

    public static @Nullable VillagerLook byIndex(int index) {
        return index < 0 || index >= values().length ? null : values()[index];
    }

    // the look she has, or null
    public static @Nullable VillagerLook of(Villager villager) {
        return villager.hasData(ModAttachments.VILLAGER_LOOK) ? byIndex(villager.getData(ModAttachments.VILLAGER_LOOK)) : null;
    }

    // The Gender Hat on a villager: null when it worked (she has her look and name now), else why not
    public static @Nullable String give(Villager villager, RandomSource random) {
        if (villager.isBaby()) return "The Gender Hat is for grown-up villagers.";
        VillagerLook had = of(villager);
        if (had != null) return "She's already " + villager.getName().getString() + ".";
        VillagerLook look = pick(random);
        villager.setData(ModAttachments.VILLAGER_LOOK, look.ordinal());
        villager.setCustomName(Component.literal(look.names.get(random.nextInt(look.names.size()))));
        if (look == RICH_WIFE) RichWife.married(villager);
        return null;
    }

    // which look a hat gives: the Rich Wife 1 time in RICH_WIFE_ODDS, else any other, evenly
    public static VillagerLook pick(RandomSource random) {
        if (random.nextInt(RICH_WIFE_ODDS) == 0) return RICH_WIFE;
        List<VillagerLook> others = java.util.Arrays.stream(values()).filter(l -> l != RICH_WIFE).toList();
        return others.get(random.nextInt(others.size()));
    }
}
