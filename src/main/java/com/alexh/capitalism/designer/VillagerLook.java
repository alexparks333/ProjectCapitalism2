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
    CHURCH_LADY("church_lady", "Church Lady", "Church Lady Brenda", "Sister Gloria", "Church Lady Dolores", "Deaconess Patty", "Church Lady Bernice"),
    CRACKHEAD_CAROL("crackhead_carol", "Crackhead", "Crackhead Carol", "Twitchy Tina", "Crackhead Debbie", "Sketchy Shirley", "Jittery Janet"),
    KAREN("karen", "Karen", "Karen", "Linda (Manager, Please)", "Karen the Second", "Sharon", "Karen With a K"),
    CAT_LADY("cat_lady", "Cat Lady", "Doris and Her 14 Cats", "Cat Lady Mildred", "Whiskers Wanda", "Crazy Cat Connie", "Agatha Meowington"),
    GYM_GIRL("gym_girl", "Gym Girl", "Kayla (Leg Day)", "Brooke the Lifter", "Protein Paige", "Gym Girl Madison", "Squat Queen Tasha"),
    GRANDMA("grandma", "Grandma", "Nana Ruth", "Granny Edna", "Grandma Mabel", "Meemaw June", "Nana Pearl"),
    GOTH("goth", "Goth", "Raven", "Morticia", "Lilith", "Ebony Darkness", "Midnight"),
    VALLEY_GIRL("valley_girl", "Valley Girl", "Tiffany", "Becky (Like, Totally)", "Brittani With an I", "Chelsea", "Kimberly"),
    HIPPIE("hippie", "Hippie", "Sunshine", "Meadow", "Moonbeam", "Rainbow", "Willow Peacefield"),
    BIKER_BABE("biker_babe", "Biker", "Roxanne", "Jolene", "Rusty Rhonda", "Harley Hannah", "Big Barb"),
    SOCCER_MOM("soccer_mom", "Soccer Mom", "Stacy (Orange Slices)", "Jen the Team Mom", "Minivan Melissa", "Soccer Mom Amy", "Heather"),
    WITCHY_AUNT("witchy_aunt", "Witchy Aunt", "Aunt Esmeralda", "Sage", "Auntie Crystal", "Aunt Moonflower", "Wanda the Wise"),
    COWGIRL("cowgirl", "Cowgirl", "Daisy Mae", "Dolly", "Rodeo Ruby", "Lasso Lucy", "Annie Oakley Jr."),
    LUNCH_LADY("lunch_lady", "Lunch Lady", "Lunch Lady Bertha", "Gladys (No Seconds)", "Sloppy Joe Doreen", "Hairnet Helga", "Lunch Lady Myrtle"),
    INFLUENCER("influencer", "Influencer", "Brittany (Link in Bio)", "Madison", "Kaylee Content", "Influencer Ava", "Sponsored Sienna"),
    TRAILER_PARK_QUEEN("trailer_park_queen", "Trailer Park Queen", "Darlene", "Crystal", "Tammy Lynn", "Bobbie Jo", "Charlene"),
    NUN("nun", "Nun", "Sister Agnes", "Sister Mary Margaret", "Sister Bernadette", "Mother Superior", "Sister Act"),
    LIBRARIAN("librarian", "Librarian", "Marian the Librarian", "Prudence (Shhh)", "Miss Dewey Decimal", "Overdue Ophelia", "Edith"),
    FORTUNE_TELLER("fortune_teller", "Fortune Teller", "Madame Zelda", "Mystic Mirabel", "Madame Esmé", "Crystal Ball Carlotta", "Psychic Sylvia"),
    PIRATE_WENCH("pirate_wench", "Pirate", "Scurvy Sue", "One-Eyed Nell", "Captain Grog Gretchen", "Bilge Rat Bess", "Saltwater Sal");

    public final String id;
    public final String title;
    public final List<String> names;

    VillagerLook(String id, String title, String... names) {
        this.id = id;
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
        VillagerLook look = values()[random.nextInt(values().length)];
        villager.setData(ModAttachments.VILLAGER_LOOK, look.ordinal());
        villager.setCustomName(Component.literal(look.names.get(random.nextInt(look.names.size()))));
        return null;
    }
}
