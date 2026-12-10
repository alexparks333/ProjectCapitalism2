# Draws Grandpa Phoenix's bunker (Cases.md): the seven crate blocks (front / side / top), the two room doors, the bunker
# decorations, and the keys (16x16 each).
#  textures/block: crate_<kind>_front|side|top (supply, blood, purge, waterlogged, bomb_site, stash, gamble),
#    terrorist_door_top|bottom, bomb_door_top|bottom, planted_bomb_top|side, sandbags, sandbags_top,
#    explosive_barrel_side|top, ammo_box_side|top|front   (the Dud TNT uses vanilla TNT's textures)
#  textures/item: case_key (the Supply Key), blood_key, purge_key, waterlogged_key, bomb_site_key, stash_key, gamble_key,
#    terrorist_room_key, bomb_room_key, terrorist_door, bomb_door
# The crate model (models/block/crate_base.json) samples: front rows 3-4 (lid edge) and 5-15 (body); side the same;
# top all of it. Run: powershell -File tools\make_bunker.ps1
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class Bunker
{
    static Bitmap img;
    static Random rng;
    static string blockDir, itemDir;
    static int Cl(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int)v; }
    static void P(int x, int y, int[] c) { if (x >= 0 && x < 16 && y >= 0 && y < 16) img.SetPixel(x, y, Color.FromArgb(255, Cl(c[0]), Cl(c[1]), Cl(c[2]))); }
    static int[] Add(int[] c, int k) { return new[] { c[0] + k, c[1] + k, c[2] + k }; }
    static int[] N(int[] c, int noise) { int n = rng.Next(-noise, noise + 1); return Add(c, n); }
    static int[] C(int r, int g, int b) { return new[] { r, g, b }; }
    static void New() { img = new Bitmap(16, 16, PixelFormat.Format32bppArgb); }
    static void Fill(int x0, int y0, int x1, int y1, int[] c, int noise) { for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) P(x, y, N(c, noise)); }
    static void SaveB(string name) { img.Save(blockDir + "\\" + name + ".png", ImageFormat.Png); }
    static void SaveI(string name) { img.Save(itemDir + "\\" + name + ".png", ImageFormat.Png); }

    // ── crates ──
    class Pal { public int[] wood, dark, corner, lockC, lid; }

    // planks with gaps every 3 rows between rows y0..y1, outline at x0/x1
    static void Planks(Pal p, int x0, int y0, int x1, int y1)
    {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++)
        {
            int[] c = (y - y0) % 3 == 2 ? p.dark : p.wood;
            P(x, y, N(c, 6));
        }
        int[] o = Add(p.dark, -25);
        for (int y = y0; y <= y1; y++) { P(x0, y, o); P(x1, y, o); }
        for (int x = x0; x <= x1; x++) P(x, y1, o);
    }

    static void LidBand(Pal p, int x0, int x1)
    {
        for (int x = x0; x <= x1; x++) { P(x, 3, N(p.lid, 5)); P(x, 4, N(Add(p.lid, -22), 5)); }
        P(x0, 3, Add(p.dark, -25)); P(x1, 3, Add(p.dark, -25)); P(x0, 4, Add(p.dark, -25)); P(x1, 4, Add(p.dark, -25));
    }

    static void Front(Pal p)
    {
        New();
        LidBand(p, 0, 15);
        Planks(p, 1, 5, 14, 15);
        foreach (int[] at in new[] { new[] { 2, 6 }, new[] { 12, 6 }, new[] { 2, 13 }, new[] { 12, 13 } })
        { P(at[0], at[1], p.corner); P(at[0] + 1, at[1], p.corner); P(at[0], at[1] + 1, p.corner); P(at[0] + 1, at[1] + 1, Add(p.corner, -25)); }
        // the lock hanging from the lid
        P(7, 5, p.lockC); P(8, 5, p.lockC); P(7, 6, p.lockC); P(8, 6, Add(p.lockC, -30)); P(7, 7, Add(p.lockC, -40)); P(8, 7, Add(p.lockC, -40)); P(7, 6, Add(p.lockC, -70));
    }

    static void Side(Pal p)
    {
        New();
        LidBand(p, 1, 14);
        Planks(p, 2, 5, 13, 15);
        // a rope handle
        int[] rope = C(170, 140, 90), ropeD = C(120, 96, 60);
        P(6, 8, rope); P(7, 9, rope); P(8, 9, rope); P(9, 8, rope); P(6, 7, ropeD); P(9, 7, ropeD);
    }

    static void Top(Pal p)
    {
        New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) P(x, y, N(x % 5 == 0 ? Add(p.lid, -14) : p.lid, 6));
        int[] o = Add(p.dark, -25);
        for (int i = 0; i < 16; i++) { P(i, 1, o); P(i, 14, o); P(0, i, o); P(15, i, o); }
        foreach (int[] at in new[] { new[] { 1, 2 }, new[] { 13, 2 }, new[] { 1, 12 }, new[] { 13, 12 } })
        { P(at[0], at[1], p.corner); P(at[0] + 1, at[1], p.corner); P(at[0], at[1] + 1, p.corner); P(at[0] + 1, at[1] + 1, Add(p.corner, -25)); }
    }

    static void Crate(string id, Pal p, Action<int> front, Action top)
    {
        Front(p); if (front != null) front(0); SaveB("crate_" + id + "_front");
        Side(p); SaveB("crate_" + id + "_side");
        Top(p); if (top != null) top(); SaveB("crate_" + id + "_top");
    }

    static void Stripes(int x0, int y0, int x1, int y1, int[] a, int[] b)
    {
        for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) P(x, y, ((x + y) / 2) % 2 == 0 ? a : b);
    }

    static void Crates()
    {
        // supply: olive army green, a cream stencilled star
        rng = new Random(762);
        Pal supply = new Pal { wood = C(92, 104, 60), dark = C(62, 70, 40), corner = C(70, 70, 66), lockC = C(214, 176, 80), lid = C(104, 116, 68) };
        int[] cream = C(224, 206, 130);
        Crate("supply", supply, f => {
            foreach (int[] q in new[] { new[] { 7, 9 }, new[] { 8, 9 }, new[] { 5, 10 }, new[] { 6, 10 }, new[] { 7, 10 }, new[] { 8, 10 }, new[] { 9, 10 }, new[] { 10, 10 },
                new[] { 6, 11 }, new[] { 7, 11 }, new[] { 8, 11 }, new[] { 9, 11 }, new[] { 6, 12 }, new[] { 9, 12 } }) P(q[0], q[1], cream);
        }, () => { for (int x = 4; x <= 11; x++) P(x, 7, cream); for (int x = 4; x <= 11; x++) P(x, 8, cream); });

        // blood moon: dark red, crimson cracks glowing through, a black lock
        rng = new Random(13);
        Pal blood = new Pal { wood = C(96, 26, 30), dark = C(58, 12, 16), corner = C(40, 30, 32), lockC = C(60, 50, 52), lid = C(110, 30, 34) };
        int[] glow = C(255, 60, 60), hot = C(255, 160, 140);
        Crate("blood", blood, f => {
            foreach (int[] q in new[] { new[] { 4, 9 }, new[] { 5, 10 }, new[] { 5, 11 }, new[] { 6, 12 }, new[] { 10, 9 }, new[] { 11, 10 }, new[] { 10, 11 }, new[] { 11, 12 } }) P(q[0], q[1], glow);
            P(5, 11, hot); P(11, 10, hot);
        }, () => {
            foreach (int[] q in new[] { new[] { 4, 5 }, new[] { 5, 6 }, new[] { 6, 6 }, new[] { 7, 7 }, new[] { 10, 9 }, new[] { 11, 10 }, new[] { 9, 10 }, new[] { 8, 11 } }) P(q[0], q[1], glow);
            P(6, 6, hot);
        });

        // purge: black, red and white hazard stripes
        rng = new Random(66);
        Pal purge = new Pal { wood = C(40, 40, 44), dark = C(22, 22, 26), corner = C(120, 120, 124), lockC = C(200, 40, 36), lid = C(48, 48, 52) };
        Crate("purge", purge, f => Stripes(2, 10, 13, 11, C(214, 36, 32), C(236, 236, 232)),
            () => Stripes(2, 6, 13, 9, C(214, 36, 32), C(236, 236, 232)));

        // waterlogged: grey-green sea-worn planks, barnacles, kelp
        rng = new Random(70);
        Pal water = new Pal { wood = C(104, 116, 100), dark = C(66, 78, 66), corner = C(96, 84, 66), lockC = C(150, 120, 70), lid = C(112, 126, 108) };
        int[] barn = C(214, 210, 196), kelp = C(58, 120, 48), kelpD = C(36, 86, 30);
        Crate("waterlogged", water, f => {
            P(3, 9, barn); P(4, 12, barn); P(12, 10, barn); P(11, 12, barn); P(5, 8, barn);
            P(13, 7, kelp); P(13, 8, kelp); P(12, 9, kelpD); P(13, 10, kelp); P(12, 11, kelp); P(13, 12, kelpD);
        }, () => { P(3, 4, barn); P(4, 4, barn); P(11, 9, barn); P(6, 11, kelp); P(7, 11, kelp); P(8, 10, kelpD); P(9, 10, kelp); });

        // bomb site: dark gunmetal, a yellow "B" stencil, yellow and black stripes on the lid
        rng = new Random(4);
        Pal bomb = new Pal { wood = C(58, 62, 66), dark = C(34, 36, 40), corner = C(110, 110, 104), lockC = C(220, 190, 40), lid = C(66, 70, 74) };
        int[] yellow = C(236, 196, 40), black = C(24, 24, 24);
        Crate("bomb_site", bomb, f => {
            // B: x 6-9, y 8-13
            for (int y = 8; y <= 13; y++) P(6, y, yellow);
            foreach (int x in new[] { 7, 8 }) { P(x, 8, yellow); P(x, 10, yellow); P(x, 13, yellow); }
            P(9, 9, yellow); P(9, 11, yellow); P(9, 12, yellow);
        }, () => { Stripes(1, 2, 14, 3, yellow, black); Stripes(1, 12, 14, 13, yellow, black); });

        // phoenix's stash: dark walnut, gold bands, an orange bird with its wings up
        rng = new Random(1);
        Pal stash = new Pal { wood = C(70, 44, 30), dark = C(44, 26, 18), corner = C(226, 180, 60), lockC = C(240, 200, 80), lid = C(82, 52, 34) };
        int[] orange = C(232, 110, 40), flame = C(255, 190, 70), gold = C(226, 180, 60);
        Crate("stash", stash, f => {
            foreach (int[] q in new[] { new[] { 4, 9 }, new[] { 5, 10 }, new[] { 6, 11 }, new[] { 11, 9 }, new[] { 10, 10 }, new[] { 9, 11 }, new[] { 7, 11 }, new[] { 8, 11 },
                new[] { 7, 12 }, new[] { 8, 12 }, new[] { 7, 13 }, new[] { 8, 13 } }) P(q[0], q[1], orange);
            P(7, 10, flame); P(8, 10, flame); P(4, 8, flame); P(11, 8, flame);
            for (int x = 1; x <= 14; x++) P(x, 14, gold);
        }, () => { for (int i = 0; i < 16; i++) { P(i, 5, gold); P(i, 10, gold); } P(7, 7, orange); P(8, 7, orange); P(7, 8, flame); P(8, 8, flame); });

        // the gamble case: black lacquer, gold corners and trim, a big gold "$" on the front, green felt and two gold
        // dice on the lid
        rng = new Random(777);
        Pal gamble = new Pal { wood = C(28, 26, 30), dark = C(14, 12, 16), corner = C(240, 196, 60), lockC = C(255, 214, 90), lid = C(36, 32, 38) };
        int[] g = C(250, 206, 70), gD = C(190, 140, 40), felt = C(30, 110, 60), pip = C(30, 26, 20);
        Crate("gamble", gamble, f => {
            // $: x 6-9, y 8-14
            for (int x = 6; x <= 9; x++) { P(x, 9, g); P(x, 11, g); P(x, 13, g); }
            P(6, 10, g); P(9, 12, g); P(7, 8, gD); P(7, 14, gD); P(8, 8, g); P(8, 14, g);
            for (int x = 1; x <= 14; x++) P(x, 15, gD);
        }, () => {
            for (int y = 3; y <= 12; y++) for (int x = 3; x <= 12; x++) P(x, y, N(felt, 5));
            foreach (int[] d in new[] { new[] { 4, 4 }, new[] { 8, 8 } })
            {
                for (int y = d[1]; y < d[1] + 4; y++) for (int x = d[0]; x < d[0] + 4; x++) P(x, y, g);
                P(d[0] + 1, d[1] + 1, pip); P(d[0] + 2, d[1] + 2, pip);
            }
            for (int i = 2; i <= 13; i++) { P(i, 2, gD); P(i, 13, gD); P(2, i, gD); P(13, i, gD); }
        });
    }

    // ── doors ──
    static void Rivets(int[] c) { foreach (int y in new[] { 1, 14 }) for (int x = 1; x < 15; x += 3) P(x, y, c); for (int y = 1; y < 15; y += 3) { P(1, y, c); P(14, y, c); } }

    static void Doors()
    {
        // the Terrorist Room Door: olive steel plates, rivets, rust streaks; a barred slit on top, a heavy hasp below
        rng = new Random(762);
        int[] steel = C(78, 84, 56), steelD = C(52, 56, 36), rivet = C(150, 150, 130), rust = C(130, 70, 34), red = C(180, 36, 28);
        for (int half = 0; half < 2; half++)
        {
            New();
            Fill(0, 0, 15, 15, steel, 5);
            for (int i = 0; i < 16; i++) { P(i, 0, steelD); P(0, i, steelD); P(15, i, steelD); if (half == 1) P(i, 15, steelD); }
            Rivets(rivet);
            for (int k = 0; k < 5; k++) { int x = 3 + rng.Next(10); for (int y = rng.Next(4); y < 6 + rng.Next(8); y++) if (rng.Next(3) > 0) P(x, y, N(rust, 10)); }
            if (half == 0)
            {
                // the slit with bars
                Fill(4, 4, 11, 7, C(14, 14, 12), 2);
                for (int x = 5; x <= 10; x += 2) for (int y = 4; y <= 7; y++) P(x, y, C(96, 96, 90));
                // a red spray-painted X
                for (int i = 0; i < 5; i++) { P(5 + i, 9 + i, red); P(10 - i, 9 + i, red); }
            }
            else
            {
                // the hasp and padlock, and a kick plate
                Fill(11, 3, 13, 4, C(120, 120, 112), 3);
                Fill(11, 5, 13, 7, C(70, 70, 64), 3);
                P(12, 6, C(20, 20, 20));
                Fill(1, 12, 14, 14, steelD, 4);
            }
            SaveB("terrorist_door_" + (half == 0 ? "top" : "bottom"));
        }

        // the Bomb Room Door: black steel, a yellow and black hazard frame; a warning sign with a bomb on top
        rng = new Random(9);
        int[] dark = C(36, 38, 40), yellow = C(236, 196, 40), black = C(18, 18, 18);
        for (int half = 0; half < 2; half++)
        {
            New();
            Fill(0, 0, 15, 15, dark, 4);
            for (int i = 0; i < 16; i++)
            {
                int[] s = ((i + half * 16) / 2) % 2 == 0 ? yellow : black;
                P(0, i, s); P(15, i, s);
                if (half == 0) P(i, 0, ((i / 2) % 2 == 0) ? yellow : black);
                else P(i, 15, ((i / 2) % 2 == 0) ? yellow : black);
            }
            if (half == 0)
            {
                // a yellow diamond sign with a black bomb and a lit fuse
                for (int y = 3; y <= 13; y++) for (int x = 3; x <= 12; x++) if (Math.Abs(x - 7.5) + Math.Abs(y - 8) <= 5.5) P(x, y, yellow);
                for (int y = 7; y <= 11; y++) for (int x = 6; x <= 9; x++) if ((x - 7.5) * (x - 7.5) + (y - 9) * (y - 9) <= 4.5) P(x, y, black);
                P(9, 6, C(120, 80, 40)); P(10, 5, C(255, 140, 40)); P(10, 4, C(255, 230, 120));
            }
            else
            {
                Stripes(1, 9, 14, 11, yellow, black);
                Fill(11, 3, 13, 5, C(150, 150, 150), 3);
                P(12, 4, C(60, 60, 60));
            }
            SaveB("bomb_door_" + (half == 0 ? "top" : "bottom"));
        }

        // the door items: each whole door, small
        rng = new Random(2);
        New();
        Fill(4, 1, 11, 14, steel, 5);
        for (int y = 1; y <= 14; y++) { P(4, y, steelD); P(11, y, steelD); }
        Fill(6, 3, 9, 4, C(14, 14, 12), 1); P(7, 3, C(96, 96, 90)); P(9, 3, C(96, 96, 90));
        P(6, 7, red); P(7, 8, red); P(8, 9, red); P(8, 7, red); P(6, 9, red);
        P(10, 9, C(120, 120, 112)); P(10, 10, C(70, 70, 64));
        SaveI("terrorist_door");
        New();
        Fill(4, 1, 11, 14, dark, 4);
        for (int y = 1; y <= 14; y++) { P(4, y, (y / 2) % 2 == 0 ? yellow : black); P(11, y, (y / 2) % 2 == 0 ? yellow : black); }
        for (int y = 3; y <= 7; y++) for (int x = 5; x <= 10; x++) if (Math.Abs(x - 7.5) + Math.Abs(y - 5) <= 3) P(x, y, yellow);
        P(7, 5, black); P(8, 5, black); Stripes(5, 10, 10, 11, yellow, black);
        SaveI("bomb_door");
    }

    // ── decorations ──
    static void Decor()
    {
        // Planted Bomb: tan clay bricks taped together, a keypad, a red light, wires
        rng = new Random(44);
        int[] clay = C(196, 176, 130), clayD = C(160, 140, 98), tape = C(90, 90, 86), wireR = C(200, 30, 30), wireB = C(40, 70, 200);
        New();
        Fill(0, 0, 15, 15, clay, 6);
        for (int x = 0; x < 16; x++) { P(x, 7, clayD); P(x, 8, clayD); }
        for (int y = 0; y < 16; y++) { P(4, y, tape); P(11, y, tape); }
        Fill(5, 4, 10, 11, C(40, 42, 44), 2);
        for (int y = 6; y <= 10; y += 2) for (int x = 6; x <= 9; x += 2) P(x, y, C(170, 176, 170));
        Fill(6, 4, 9, 4, C(90, 200, 120), 6);
        P(10, 5, C(255, 40, 30));
        P(3, 3, wireR); P(2, 4, wireR); P(2, 5, wireR); P(12, 10, wireB); P(13, 11, wireB); P(13, 12, wireB);
        SaveB("planted_bomb_top");
        New();
        Fill(0, 0, 15, 15, clay, 6);
        for (int x = 0; x < 16; x++) P(x, 13, clayD);
        for (int y = 0; y < 16; y++) { P(4, y, tape); P(11, y, tape); }
        P(6, 12, wireR); P(7, 13, wireR); P(9, 12, wireB);
        SaveB("planted_bomb_side");

        // Sandbags: tan bags laid like bricks, dark seams, tied ends
        rng = new Random(5);
        int[] sand = C(186, 164, 116), seam = C(120, 104, 70);
        New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
        {
            int row = y / 4, off = row % 2 == 0 ? 0 : 4;
            bool edge = y % 4 == 3 || (x + off) % 8 == 7;
            int[] c = edge ? seam : ((y % 4 == 0) ? Add(sand, 12) : sand);
            P(x, y, N(c, 7));
        }
        SaveB("sandbags");
        New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) P(x, y, N((y % 8 == 7 || x % 8 == 7) ? seam : Add(sand, 8), 7));
        SaveB("sandbags_top");

        // Explosive Barrel: a red drum, dark ribs, a yellow band with a black flame
        rng = new Random(77);
        int[] drum = C(176, 34, 28), drumD = C(120, 22, 18), band = C(236, 196, 40);
        New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++) P(x, y, N(x % 6 == 0 ? drumD : drum, 6));
        for (int x = 0; x < 16; x++) { P(x, 2, drumD); P(x, 13, drumD); P(x, 0, drumD); P(x, 15, drumD); }
        Fill(0, 6, 15, 9, band, 4);
        P(7, 9, C(20, 20, 20)); P(8, 9, C(20, 20, 20)); P(7, 8, C(20, 20, 20)); P(8, 7, C(20, 20, 20)); P(6, 8, C(20, 20, 20)); P(8, 8, C(20, 20, 20)); P(7, 6, C(20, 20, 20));
        SaveB("explosive_barrel_side");
        New();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16; x++)
        {
            double d = Math.Sqrt((x - 7.5) * (x - 7.5) + (y - 7.5) * (y - 7.5));
            P(x, y, N(d > 6.5 ? drumD : d > 5.5 ? C(130, 130, 126) : C(150, 150, 146), 5));
        }
        Fill(9, 4, 10, 5, C(80, 80, 78), 2);
        SaveB("explosive_barrel_top");

        // Ammo Box: an olive steel can, a yellow stripe, a latch, a handle on top
        rng = new Random(762);
        int[] can = C(88, 98, 56), canD = C(60, 68, 38);
        New();
        Fill(0, 0, 15, 15, can, 5);
        for (int x = 0; x < 16; x++) { P(x, 0, canD); P(x, 15, canD); P(x, 4, canD); }
        Fill(0, 8, 15, 9, C(214, 186, 60), 4);
        SaveB("ammo_box_side");
        New();
        Fill(0, 0, 15, 15, can, 5);
        for (int x = 0; x < 16; x++) { P(x, 0, canD); P(x, 15, canD); P(x, 4, canD); }
        Fill(0, 8, 15, 9, C(214, 186, 60), 4);
        Fill(6, 1, 9, 6, C(120, 120, 110), 3);
        P(7, 5, C(60, 60, 56)); P(8, 5, C(60, 60, 56));
        SaveB("ammo_box_front");
        New();
        Fill(0, 0, 15, 15, Add(can, 10), 5);
        for (int i = 0; i < 16; i++) { P(i, 0, canD); P(i, 15, canD); P(0, i, canD); P(15, i, canD); }
        for (int x = 4; x <= 11; x++) P(x, 7, C(40, 40, 38));
        P(4, 8, C(40, 40, 38)); P(11, 8, C(40, 40, 38));
        SaveB("ammo_box_top");
    }

    // ── keys ──
    // a key: a ring at the top left, a shaft to the bottom right, teeth, a tag hanging from the ring
    static void Key(int[] metal, int[] tag, int[] mark)
    {
        New();
        int[] dark = Add(metal, -60), light = Add(metal, 30), tagD = Add(tag, -60);
        foreach (int[] q in new[] { new[] { 3, 2 }, new[] { 4, 2 }, new[] { 5, 2 }, new[] { 2, 3 }, new[] { 6, 3 }, new[] { 2, 4 }, new[] { 6, 4 }, new[] { 2, 5 }, new[] { 6, 5 }, new[] { 3, 6 }, new[] { 4, 6 }, new[] { 5, 6 } }) P(q[0], q[1], metal);
        P(3, 2, light); P(2, 3, light); P(6, 5, dark); P(5, 6, dark);
        for (int i = 0; i < 7; i++) { P(6 + i, 6 + i, metal); P(7 + i, 6 + i, dark); }
        P(11, 12, metal); P(10, 13, metal); P(11, 13, dark); P(12, 14, metal); P(13, 13, dark); P(9, 11, metal); P(8, 12, dark);
        P(4, 7, C(90, 70, 50)); P(4, 8, C(90, 70, 50));
        for (int y = 9; y <= 12; y++) for (int x = 2; x <= 5; x++) P(x, y, (x == 5 || y == 12) ? tagD : tag);
        if (mark != null) { P(3, 10, mark); P(4, 10, mark); P(3, 11, mark); }
    }

    // a big room key: a heavy square bow, a long shaft, big teeth, a tag
    static void RoomKey(int[] metal, int[] tag, int[] mark)
    {
        New();
        int[] dark = Add(metal, -55), light = Add(metal, 35);
        for (int y = 1; y <= 6; y++) for (int x = 1; x <= 6; x++) if (x == 1 || x == 6 || y == 1 || y == 6) P(x, y, (x == 1 || y == 1) ? light : metal);
        Fill(3, 3, 4, 4, Add(metal, -90), 0);
        for (int i = 0; i < 8; i++) { P(6 + i, 6 + i, metal); P(7 + i, 6 + i, dark); P(6 + i, 7 + i, dark); }
        Fill(9, 12, 10, 13, metal, 3); Fill(12, 9, 13, 10, metal, 3); P(11, 14, dark); P(14, 11, dark);
        for (int y = 8; y <= 13; y++) for (int x = 1; x <= 5; x++) P(x, y, (x == 5 || y == 13) ? Add(tag, -60) : tag);
        P(3, 7, C(90, 70, 50));
        if (mark != null) foreach (int[] q in new[] { new[] { 2, 9 }, new[] { 3, 9 }, new[] { 4, 9 }, new[] { 3, 10 }, new[] { 3, 11 }, new[] { 3, 12 } }) P(q[0], q[1], mark);
    }

    static void Keys()
    {
        rng = new Random(5);
        int[] brass = C(222, 184, 86);
        Key(brass, C(104, 116, 68), C(224, 206, 130)); SaveI("case_key");
        Key(brass, C(150, 24, 30), C(255, 90, 80)); SaveI("blood_key");
        Key(C(200, 200, 204), C(214, 36, 32), C(240, 240, 236)); SaveI("purge_key");
        Key(C(170, 150, 100), C(60, 140, 140), C(214, 210, 196)); SaveI("waterlogged_key");
        Key(C(150, 150, 150), C(236, 196, 40), C(24, 24, 24)); SaveI("bomb_site_key");
        Key(C(240, 200, 80), C(232, 110, 40), C(255, 220, 120)); SaveI("stash_key");
        Key(C(250, 206, 70), C(30, 110, 60), C(255, 236, 140)); SaveI("gamble_key");
        // the room keys: iron with an orange tag and a T; black with a red tag and a bomb's mark
        RoomKey(C(150, 152, 150), C(224, 102, 42), C(250, 230, 200)); SaveI("terrorist_room_key");
        RoomKey(C(70, 72, 76), C(200, 30, 30), C(236, 196, 40)); SaveI("bomb_room_key");
    }

    public static void Make(string blocks, string items)
    {
        blockDir = blocks; itemDir = items;
        Crates(); Doors(); Decor(); Keys();
    }
}
'@
$root = Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures'
[Bunker]::Make((Resolve-Path (Join-Path $root 'block')).Path, (Resolve-Path (Join-Path $root 'item')).Path)
'saved'
