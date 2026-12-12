// Paints Friendsville's fishing looks (Friendsville.md > Island fish, Fishing.md > Plaques), and nothing else:
//  - the 10 island fish trophies' textures (textures/entity/plaque/<id>.png, 64 x 64, client/FishTrophies' zones), in the
//    same ramp-dithered way as the mainland's (FishTex.cs), with two island patterns: "pineapple" (a diamond lattice)
//    and "spots";
//  - the island plaque boards (textures/entity/fish_plaque_island*.png, the BoatKit layout like fish_plaque.png):
//    bamboo and rope (Uncommon, Rare), polished teak and pearl (Epic), carved tiki wood and gold (Legendary), pink coral,
//    gold and pearls with sea-glow runes (Mythic);
//  - the item icons of Salty's finds (textures/item/): the Postcard in a Bottle, the Sunken Tiki Chest, the Island Postcard.
// Part of BoatTex (compiled with tools/BoatTex.cs, tools/BloodDecorTex.cs and tools/FishTex.cs). Run by
// tools/make_island_fishing.ps1 (MakeIslandFishing), so no other boat or fish texture is painted again.
using System;
using System.Collections.Generic;
using System.Drawing;

public static partial class BoatTex
{
    public static string MakeIslandFishing(string entityDir, string itemDir)
    {
        MakeIslandIcons(itemDir);
        MakeIslandTrophies(entityDir);
        MakeIslandBoards(entityDir);
        return "saved";
    }

    // ── the trophies ──

    static void PaintIslandTrophy(string dir, TrophyStyle s, Color[] lattice)
    {
        var px = new Color[64, 64];
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) px[x, y] = Clear;
        Func<int, int, Color[]> swap = null;
        Func<int, int, int> mottle = null;
        if (s.Pattern == "pineapple") swap = (x, y) => ((x + y) % 6 == 0 || (x - y + 60) % 6 == 0) ? lattice : null;
        if (s.Pattern == "spots") swap = (x, y) => (Smooth(x * 0.55 + 2, y * 0.55 + 5, 77) > 0.72) ? new[] { s.Dark, s.Dark, s.Dark } : null;
        if (s.Pattern == "koi") swap = (x, y) => Smooth(x * 0.22 + 3, y * 0.3 + 1, 31) > 0.62 ? s.Accent2 : null;
        if (s.Pattern == "mottle") mottle = (x, y) => Smooth(x * 0.35, y * 0.35, 41) > 0.6 ? -1 : 0;
        RampZone(px, 0, 0, 32, 16, s.Back, 11, s.Alpha, true, mottle, swap);                                   // BACK
        RampZone(px, 32, 0, 32, 16, s.Belly, 12, s.Alpha, false, null, null);                                  // BELLY
        RampZone(px, 0, 16, 32, 16, s.Side, 13, s.Alpha, true, mottle, swap);                                  // SIDE
        RampZone(px, 32, 16, 32, 16, s.Fin, 14, s.FinAlpha, false, (x, y) => x % 3 == 0 ? -1 : 0, null);      // FIN
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++)
        {
            px[x, 32 + y] = (x + y) % 5 == 0 ? Mul(s.Eye, 1.6) : s.Eye;                                         // EYE
            px[8 + x, 32 + y] = Hash(x, y, 15) > 0.8 ? Mul(s.White, 0.9) : s.White;                             // WHITE
            px[16 + x, 32 + y] = Hash(x, y, 16) > 0.75 ? Mul(s.Mouth, 1.3) : s.Mouth;                           // MOUTH
            px[24 + x, 32 + y] = Hash(x, y, 17) > 0.75 ? Mul(s.Dark, 1.4) : s.Dark;                             // DARK
        }
        RampZone(px, 32, 32, 32, 16, s.Accent, 18, 255, false, null, null);                                    // ACCENT
        RampZone(px, 0, 48, 32, 16, s.Accent2, 19, s.Alpha, false, null, null);                                // ACCENT2
        RampZone(px, 32, 48, 32, 16, s.Glow, 20, 255, false, null, null);                                      // GLOW
        RampZone(px, 0, 40, 32, 8, s.Band ?? s.Accent, 21, s.Alpha, false, null, null);                        // BAND
        System.IO.Directory.CreateDirectory(dir);
        Save(px, 64, 64, System.IO.Path.Combine(dir, s.Id + ".png"), (x, y) => true);
    }

    static void MakeIslandTrophies(string entityDir)
    {
        string dir = System.IO.Path.Combine(entityDir, "plaque");
        // the Friendly Grouper: warm brown-orange, dark spots all over, a cream belly, pink lips and cheeks
        PaintIslandTrophy(dir, new TrophyStyle { Id = "friendly_grouper", Pattern = "spots",
            Back = Ramp("7A4A24", "945C2E", "AE7038", "C48446"), Side = Ramp("A4652E", "BE7A3A", "D49048", "E6A65C"), Belly = Ramp("E4C89A", "F0DAB4", "F8E8CC", "FFF4E2"),
            Fin = Ramp("6A3E1E", "84502A", "9E6436"), Accent = Ramp("D46A7A", "E8848E", "F4A0A8", "FFBCC2"), Accent2 = Ramp("E4C89A", "F0DAB4"), Glow = Ramp("FFFFFF", "FFFFFF"),
            Dark = Hex("4A2A14"), Eye = Hex("140C0A"), Mouth = Hex("4A1418") }, null);
        // the Pineapple Parrotfish: pineapple gold with a dark lattice of diamonds, a pale belly, leafy green crown, a white beak
        PaintIslandTrophy(dir, new TrophyStyle { Id = "pineapple_parrotfish", Pattern = "pineapple",
            Back = Ramp("C88A18", "DCA022", "ECB838", "F8D058"), Side = Ramp("D89C22", "EAB230", "F6C844", "FFDC6A"), Belly = Ramp("F2E0A0", "F8EAB8", "FFF4D2", "FFFAE8"),
            Fin = Ramp("D86A20", "EC8430", "F89E48", "FFB868"), Accent = Ramp("2E7A2A", "3E9636", "56B04A", "78C864"), Accent2 = Ramp("F2E0A0", "F8EAB8"), Glow = Ramp("FFFFFF", "FFFFFF"),
            White = Hex("F4F0E0"), Eye = Hex("0C140C"), Mouth = Hex("3A2410") }, Ramp("6A4A10", "7E5A18", "906A20"));
        // the Sandy Sole: speckled sand, a frilly sandy fin all round
        PaintIslandTrophy(dir, new TrophyStyle { Id = "sandy_sole", Pattern = "mottle",
            Back = Ramp("A28C62", "B8A276", "CCB68A", "DECAA0"), Side = Ramp("AE9870", "C2AC84", "D6C098", "E6D4AE"), Belly = Ramp("E8DCC0", "F2E8D2", "FAF4E6"),
            Fin = Ramp("9C8660", "B09A72", "C4AE86"), Accent = Ramp("A28C62", "B8A276", "CCB68A"), Accent2 = Ramp("C2AC84", "D6C098"), Glow = Ramp("FFFFFF", "FFFFFF"),
            Eye = Hex("1A140C"), Mouth = Hex("5A3A28") }, null);
        // the Pen Pal Puffer: soft yellow with brown freckles, a white belly; a cream letter tied with string, a red wax seal (MOUTH: the smile is red too)
        PaintIslandTrophy(dir, new TrophyStyle { Id = "pen_pal_puffer", Pattern = "spots",
            Back = Ramp("C8A448", "DCBA5C", "ECCE72", "F8E08C"), Side = Ramp("D8B456", "EAC86A", "F6DA82", "FFE89E"), Belly = Ramp("EEE8D8", "F6F2E6", "FCFAF2", "FFFFFF"),
            Fin = Ramp("D08A3A", "E4A04E", "F2B866"), Accent = Ramp("C8A448", "DCBA5C"), Accent2 = Ramp("E4D8B8", "EEE4C8", "F6EEDA", "FCF8EE"), Glow = Ramp("FFFFFF", "FFFFFF"),
            Band = Ramp("7A5A34", "8E6C42", "A27E50"), Dark = Hex("9A6A38"), Eye = Hex("100C0C"), Mouth = Hex("B82030") }, null);
        // the Twin Seahorses: coral orange, paler ridges, little gold crowns
        PaintIslandTrophy(dir, new TrophyStyle { Id = "twin_seahorses",
            Back = Ramp("B84A22", "CC5C2C", "DE7038", "EC8648"), Side = Ramp("D06030", "E2763C", "F08C4E", "FAA466"), Belly = Ramp("F4C49A", "FAD6B4", "FFE6CE"),
            Fin = Ramp("F4A87A", "FABC94", "FFD0B0"), Accent = Ramp("C8941C", "E8B430", "FFD24A", "FFE88A"), Accent2 = Ramp("F4C49A", "FAD6B4"), Glow = Ramp("FFFFFF", "FFFFFF"),
            Band = Ramp("E88A50", "F4A26A", "FFBC88"), Eye = Hex("140A08"), Mouth = Hex("5A2010") }, null);
        // the Tiki Tang: royal blue, a black band, a yellow tail; the mask carved in brown wood, dark grooves, white teeth
        PaintIslandTrophy(dir, new TrophyStyle { Id = "tiki_tang",
            Back = Ramp("10287A", "18389A", "2448B4", "3460CC"), Side = Ramp("1C40B0", "2A54CA", "3C6CE0", "5486F0"), Belly = Ramp("4C78D8", "6A92E8", "88ACF4"),
            Fin = Ramp("0E205E", "162E7C", "203E98"), Accent = Ramp("6A3E1C", "84502A", "9E6438", "B47A48"), Accent2 = Ramp("D8A818", "ECC024", "F8D63C", "FFE870"), Glow = Ramp("FFFFFF", "FFFFFF"),
            Band = Ramp("0A0A14", "14141E", "1E1E2A"), Dark = Hex("24120A"), White = Hex("F4EEDC"), Eye = Hex("0A0A10"), Mouth = Hex("101018") }, null);
        // the Green Fairy Eel: bright moray green, a yellow-green belly, sparkles and wings glowing mint and gold
        PaintIslandTrophy(dir, new TrophyStyle { Id = "green_fairy_eel", Pattern = "mottle",
            Back = Ramp("1E6A2A", "288036", "349844", "44B054"), Side = Ramp("2A8034", "389842", "4AB052", "62C466"), Belly = Ramp("A8C850", "BCD866", "D0E67E", "E2F09A"),
            Fin = Ramp("2E8A3A", "40A04A", "56B65C"), Accent = Ramp("3A9A46", "4EB058", "66C46C"), Accent2 = Ramp("2A8034", "389842"), Glow = Ramp("A8FFD8", "D4FFE8", "FFF8C0", "FFFFFF"),
            Eye = Hex("0C140A"), Mouth = Hex("1A2A10"), White = Hex("F4F8E8") }, null);
        // Jackpot Jack: gleaming gold, an olive back, a gold coin, the 7 in deep red
        PaintIslandTrophy(dir, new TrophyStyle { Id = "jackpot_jack",
            Back = Ramp("7A6A20", "948028", "AE9832", "C4AE40"), Side = Ramp("D8A820", "EEC030", "FCD848", "FFEC88"), Belly = Ramp("F6E6A8", "FCF0C4", "FFF8E0", "FFFFF4"),
            Fin = Ramp("E0B020", "F2C838", "FFDC5A"), Accent = Ramp("A87A10", "D09E1C", "F2C030", "FFE070"), Accent2 = Ramp("F6E6A8", "FCF0C4"), Glow = Ramp("FFF4C0", "FFFAE0", "FFFFFF"),
            Dark = Hex("A01020"), Eye = Hex("100C04"), Mouth = Hex("4A3008") }, null);
        // the Reef Manta Ray: inky blue-black back, white shoulder patches and leading edge, a dark ridge
        PaintIslandTrophy(dir, new TrophyStyle { Id = "reef_manta_ray",
            Back = Ramp("0E1420", "161E2E", "20293C", "2C364C"), Side = Ramp("161E2E", "20293C", "2C364C"), Belly = Ramp("D8DEE6", "E8ECF0", "F4F6F8", "FFFFFF"),
            Fin = Ramp("121A28", "1C2536", "283246"), Accent = Ramp("D8DEE6", "E8ECF0"), Accent2 = Ramp("C8D0DA", "DCE2EA", "ECF0F4", "F8FAFC"), Glow = Ramp("FFFFFF", "FFFFFF"),
            Band = Ramp("080C14", "0E141E", "161E2A"), Dark = Hex("0A0E16"), Eye = Hex("040408"), Mouth = Hex("3A4250") }, null);
        // the Fountain Koi: pearl white with gold koi patches, gold whiskers; fins and the water glowing white-gold and sea-glass
        PaintIslandTrophy(dir, new TrophyStyle { Id = "fountain_koi", Pattern = "koi",
            Back = Ramp("E8E4DA", "F2EFE6", "F8F6F0", "FFFFFF"), Side = Ramp("ECE8DE", "F4F2EA", "FAF9F4", "FFFFFF"), Belly = Ramp("F4F2EC", "FAF9F6", "FFFFFF"),
            Fin = Ramp("F2D88A", "F8E6A8", "FFF2CC"), Accent = Ramp("C8941C", "E8B430", "FFD24A", "FFE88A"), Accent2 = Ramp("D8A020", "ECB838", "F8CE58", "FFE084"),
            Glow = Ramp("B8F4FF", "E0FAFF", "FFF4C8", "FFFFFF"), Eye = Hex("1A1006"), Mouth = Hex("8A4A20") }, null);
    }

    // ── the island boards (the BoatKit zones the board uses: DARKWOOD the board, OLDWOOD the rim, BRASS the plate,
    // GOLD the top strip and edging, CHROME (Epic up) the plate edge, rosettes and screws, ENGINE the screws (spikes on
    // a Mythic), RED its jewels, ICE its glowing runes) ──

    static Color Bamboo(double u, double v)
    {
        // culms running along the board, 4 texels thick, rounded, a node every so often, each a little different
        int culm = (int)Math.Floor(v / 4.0);
        double fv = (v - culm * 4.0) / 4.0;
        double shade = 0.72 + 0.38 * Math.Sin(Math.PI * fv);
        Color baseC = Mix(Rgb(196, 176, 96), Rgb(214, 196, 120), Hash(culm, 3, 301));
        double nodeAt = (u + culm * 5.3) % 13.0;
        if (nodeAt < 0.9) return Mul(Rgb(124, 104, 52), shade);
        if (fv < 0.1) return Mul(Rgb(110, 92, 46), 1.0);
        return Mul(baseC, shade * (0.95 + 0.08 * Fbm(u * 0.3, v * 2.0, 302)));
    }

    static Color Rope(double u, double v)
    {
        double t = ((u + v) * 0.9) % 2.0;
        Color c = t < 1.0 ? Rgb(196, 160, 100) : Rgb(150, 116, 66);
        return Mul(c, 0.9 + 0.2 * Hash((int)(u * S), (int)(v * S), 303));
    }

    static Color Pearl(double u, double v)
    {
        double a = Math.Sin(u * 1.3 + v * 0.9), b = Math.Sin(u * 0.7 - v * 1.6 + 1.0);
        Color c = Mix(Rgb(246, 240, 236), Rgb(236, 220, 240), 0.5 + 0.5 * a);
        return Mix(c, Rgb(214, 240, 236), 0.3 + 0.3 * b);
    }

    static Color TikiCarving(double u, double v)
    {
        // warm carved wood, rows of zigzag grooves and a little tiki face now and then
        Color wood = Mul(Planks(Rgb(120, 74, 38), u, v, 4.0, 311, 0.6), 0.95 + 0.1 * Fbm(u * 0.4, v * 0.4, 312));
        double row = v % 8.0;
        double zig = Math.Abs(((u * 0.5) % 2.0) - 1.0) * 3.0 + 2.5;
        if (Math.Abs(row - zig) < 0.55) return Mul(wood, 0.45);
        int cell = (int)Math.Floor(u / 16.0);
        double cu = u - cell * 16.0;
        if (row < 2.0 && (cu > 5 && cu < 7 || cu > 9 && cu < 11)) return Mul(wood, 0.5);
        return wood;
    }

    static Color Coral(double u, double v)
    {
        double n = Fbm(u * 0.5, v * 0.5, 321);
        Color c = Mix(Rgb(236, 116, 132), Rgb(255, 170, 168), n);
        // pores
        if (Hash((int)(u * 1.5), (int)(v * 1.5), 322) > 0.86) c = Mul(c, 0.72);
        return Mul(c, 0.9 + 0.18 * Math.Max(0, Math.Sin(u * 0.5 + v * 0.3)));
    }

    static void IslandBoard(string entityDir, string name, int style)
    {
        img = new Color[N, N];
        glow = new bool[N, N];
        glowColor = new Color[N, N];
        Common(Make("fish_plaque"));
        Zone(168, 44, 40, 40, BlackIron, false);
        if (style == 0)
        {
            // bamboo, a rope rim and edging, a plate of pale driftwood, dark coconut-shell screws
            Zone(192, 84, 64, 32, Bamboo, false);
            Zone(128, 148, 64, 32, Rope, false);
            Zone(128, 44, 40, 40, (u, v) => Mul(Planks(Rgb(206, 196, 176), u, v, 5.0, 331, 0.5), 0.92 + 0.12 * Fbm(u * 0.3, v * 3.0, 332)), false);
            Zone(224, 32, 32, 12, Rope, false);
            Zone(168, 44, 40, 40, (u, v) => Mix(Rgb(52, 34, 20), Rgb(96, 64, 38), Fbm(u, v, 333)), false);
        }
        else if (style == 1)
        {
            // polished golden teak, a darker teak rim, mother-of-pearl plate, pearl rosettes and screws, a pale gold strip
            Zone(192, 84, 64, 32, (u, v) => Mul(Planks(Rgb(168, 104, 52), u, v, 3.0, 341, 0.7), 0.92 + 0.22 * Math.Max(0, Math.Sin(u * 0.45 + v * 0.25))), false);
            Zone(128, 148, 64, 32, (u, v) => Mix(Rgb(70, 40, 20), Rgb(116, 70, 36), Math.Abs(Math.Sin(u * 1.4) * Math.Cos(v * 1.2)) * 0.8 + 0.2 * Fbm(u, v, 342)), false);
            Zone(128, 44, 40, 40, Pearl, false);
            Zone(168, 20, 24, 24, Pearl, false);
            Zone(224, 32, 32, 12, (u, v) => GoldLeaf(u, v, 8), false);
        }
        else if (style == 2)
        {
            // carved tiki wood, a dark carved rim, gold leaf, a plate of dark polished wood for the gold lettering
            Zone(192, 84, 64, 32, TikiCarving, false);
            Zone(128, 148, 64, 32, (u, v) => Mix(Rgb(40, 22, 12), Rgb(74, 44, 24), Fbm(u * 0.6, v * 0.6, 351)), false);
            Zone(128, 44, 40, 40, (u, v) => Mix(Rgb(28, 16, 10), Rgb(46, 28, 18), 0.5 + 0.3 * Math.Sin(v * 0.5)), false);
            Zone(224, 32, 32, 12, (u, v) => GoldLeaf(u, v, 9), false);
            Zone(168, 20, 24, 24, (u, v) => GoldLeaf(u, v, 10), false);
        }
        else
        {
            // pink coral, a deep-red coral rim, a heavy gold frame, a deep-sea plate for the glowing letters, branch coral
            // for the spikes, pearls for the jewels, sea-glow runes
            Zone(192, 84, 64, 32, Coral, false);
            Zone(128, 148, 64, 32, (u, v) => Mix(Rgb(150, 30, 52), Rgb(204, 70, 86), Fbm(u * 0.7, v * 0.7, 361)), false);
            Zone(128, 44, 40, 40, (u, v) => Mix(Rgb(8, 20, 36), Rgb(18, 36, 58), 0.5 + 0.3 * Math.Sin(v * 0.5)), false);
            Zone(224, 32, 32, 12, (u, v) => GoldLeaf(u, v, 11), false);
            Zone(168, 20, 24, 24, Pearl, false);
            Zone(168, 44, 40, 40, (u, v) => Mix(Rgb(255, 196, 200), Rgb(255, 236, 232), Fbm(u * 0.8, v * 0.8, 362)), false);
            Zone(192, 32, 32, 12, Pearl, false);
            Zone(128, 116, 64, 32, (u, v) => Mix(Rgb(90, 255, 220), Rgb(255, 190, 230), 0.5 + 0.5 * Math.Sin(u * 2 + v)), false);
        }
        Save(img, N, N, System.IO.Path.Combine(entityDir, name + ".png"), (x, y) => true);
    }

    static void MakeIslandBoards(string entityDir)
    {
        IslandBoard(entityDir, "fish_plaque_island", 0);
        IslandBoard(entityDir, "fish_plaque_island_epic", 1);
        IslandBoard(entityDir, "fish_plaque_island_legendary", 2);
        IslandBoard(entityDir, "fish_plaque_island_mythic", 3);
    }

    // ── the icons ──

    static void MakeIslandIcons(string itemDir)
    {
        // Postcard in a Bottle: a sea-glass bottle, its cork, a sunny yellow postcard rolled up inside (teal and coral stripes)
        PixelIcon(itemDir, "postcard_in_a_bottle",
            "a=D08A50 b=A0663A f=6E4224 c=E0F4FF e=9CCCE8 g=3E7EAA h=C8E8F8 p=FFE68A q=3EC0C8 r=FF6A5A w=7FE0D8 W=40B8C0", new[] {
            "................",
            "................",
            ".......aab......",
            "......aabbf.....",
            "......cebbe.....",
            ".......e.g......",
            ".......e.g......",
            "......c...g.....",
            ".....c.pqp.g....",
            "....c.pprqpg....",
            "....cepprqpg....",
            "....e.pprqhg....",
            "....gwwpqwhg....",
            ".....gWWWWg.....",
            "......ggggg.....",
            "................" });
        // Sunken Tiki Chest: a chest of bamboo culms bound with rope, a carved tiki-face lock, barnacles, weed, a hibiscus on top
        PixelIcon(itemDir, "sunken_tiki_chest",
            "o=2A1E0A b=C8B060 B=E8D488 n=7A6A30 d=A08A40 r=7A5A2A R=B08850 f=FF4A7A F=FFD040 w=EEE8D8 W=A8A090 s=4E9A4A S=2E6A30 k=2A1608 t=8A5A2A", new[] {
            "......ff........",
            ".....fFFf.......",
            "..ooooffoooooo..",
            ".oBBBnBBBBBnBBo.",
            ".obbbnbbbbbnbbo.",
            ".oRrRrRttRrRrRo.",
            ".oBBBnBkkBBnBBo.",
            ".obbbnbttbbnwbo.",
            ".odddndkkddndWo.",
            ".oBBBnBBBBBnBBo.",
            ".obbbnbbwbbnbbo.",
            ".oRrRrRrRrRrRro.",
            "SobbbnbbbbbnbWoS",
            "sooooooooooooooS",
            "s..............s",
            "................" });
        // Island Postcard: a bright picture postcard: a sun in a blue sky, a palm, the sea and the sand, a red-edged stamp
        PixelIcon(itemDir, "island_postcard",
            "o=3A5A7A s=7FD4F4 S=B8ECFF y=FFE14A Y=FFB830 g=3AA040 G=226A2A t=8A5A2A a=F4DCA0 A=E0C07A w=2E9AD8 W=5ABCE8 m=E83A3A M=FFFFFF", new[] {
            "................",
            "................",
            "................",
            "oooooooooooooooo",
            "oSSSSSSSSyySSmmo",
            "oSgGgSSSyYYySmMo",
            "ogGgGgSSSyySSmmo",
            "osSGtsssssssssso",
            "osssstssssssssso",
            "oWwWwtwWwWwWwWwo",
            "owWwatawWwWwWwWo",
            "oaaaaaaaAaaaaAao",
            "oooooooooooooooo",
            "................",
            "................",
            "................" });
    }
}
