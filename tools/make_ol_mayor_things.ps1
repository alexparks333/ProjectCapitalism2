# Draws the Ol' Mayor's things (OlMayor.md):
#  - textures/entity/ol_mayor_trunk.png (128x64) for client/OlMayorTrunkRenderer: his Old Trunk, dark oak boards with
#    darker seams, iron bands over the body and across the lid, brass corners, a brass lock with a keyhole, iron
#    handles, brass feet. The boxes below match the renderer's texOffs and sizes (u, v, w, h, d).
#  - textures/item/ol_mayor_key.png: an old brass skeleton key.
#  - textures/item/mayoral_blessing.png: a royal-blue book with gold edges and the town's gold seal.
#  - textures/item/rocking_chair.png: an oak rocking chair from the side, with its red cushion.
#  - textures/item/old_faithful.png, old_faithful_cast.png: his weathered fishing rod (with and without its line).
#  - textures/item/ear_trumpet.png, daylight_lantern.png, cod_cannon.png: his brass ear trumpet, his sunny lantern, his
#    cod-loaded blunderbuss.
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class OlMayorThings
{
    static Bitmap img;
    static Random rng = new Random(1906);
    static int Cl(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int)v; }
    static void P(int x, int y, int r, int g, int b) { if (x >= 0 && x < img.Width && y >= 0 && y < img.Height) img.SetPixel(x, y, Color.FromArgb(255, Cl(r), Cl(g), Cl(b))); }
    static void P(int x, int y, int[] c) { P(x, y, c[0], c[1], c[2]); }
    static void Rect(int x, int y, int w, int h, int[] c, int noise)
    {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int n = rng.Next(-noise, noise + 1); P(x + i, y + j, c[0] + n, c[1] + n, c[2] + n); }
    }
    static int[] Add(int[] c, int k) { return new[] { c[0] + k, c[1] + k, c[2] + k }; }

    static readonly int[] OAK = { 92, 58, 32 }, SEAM = { 52, 32, 18 }, IRON = { 88, 90, 96 }, IRON_DARK = { 58, 60, 66 };
    static readonly int[] BRASS = { 206, 164, 70 }, BRASS_DARK = { 150, 112, 40 };

    // boards running along a face (seams every 4 rows), with a little grain
    static void Boards(int x, int y, int w, int h, int shade)
    {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++)
        {
            int n = rng.Next(-6, 7);
            bool seam = (j % 4) == 3;
            int[] c = seam ? SEAM : Add(OAK, shade + ((i * 7 + j * 3) % 11 == 0 ? -10 : 0));
            P(x + i, y + j, c[0] + n, c[1] + n, c[2] + n);
        }
    }
    // a box's six faces as boards (top lighter, bottom darker)
    static void BoardBox(int u, int v, int w, int h, int d)
    {
        Boards(u + d, v, w, d, 10);
        Boards(u + d + w, v, w, d, -14);
        Boards(u, v + d, d, h, -6);
        Boards(u + d, v + d, w, h, 0);
        Boards(u + d + w, v + d, d, h, -6);
        Boards(u + 2 * d + w, v + d, w, h, -4);
    }
    // an iron band down a face, from y to y+h, 2 wide, with rivets
    static void Band(int x, int y, int h)
    {
        for (int j = 0; j < h; j++) { P(x, y + j, IRON); P(x + 1, y + j, IRON_DARK); }
        for (int j = 1; j < h; j += 4) P(x, y + j, 150, 152, 158);
    }
    static void Corner(int x, int y, int w, int h) { Rect(x, y, w, h, BRASS, 8); P(x, y, 236, 204, 110); }

    static void Trunk(string dir)
    {
        img = new Bitmap(128, 64, PixelFormat.Format32bppArgb);
        // ── body 28x12x16 at 0,0 ──
        BoardBox(0, 0, 28, 12, 16);
        int[] bands = { 4, 13, 22 };
        foreach (int b in bands)
        {
            Band(16 + b, 16, 12);          // front
            Band(60 + b, 16, 12);          // back
            Band(44 + b, 0, 16);           // (underneath)
        }
        foreach (int s in new[] { 0, 44 }) { Band(s + 4, 16, 12); Band(s + 10, 16, 12); } // the ends
        // inside (the body's top, seen with the lid up): red velvet in a dark wooden rim
        Rect(16, 0, 28, 16, new[] { 52, 32, 18 }, 4);
        for (int y = 1; y < 15; y++) for (int x = 17; x < 43; x++) { int n = rng.Next(-8, 9); bool fold = (x + y) % 5 == 0; P(x, y, (fold ? 96 : 120) + n, (fold ? 22 : 30) + n, (fold ? 22 : 30) + n); }
        // brass corners on the front and back
        foreach (int fx in new[] { 16, 60 }) { Corner(fx, 16, 3, 3); Corner(fx + 25, 16, 3, 3); Corner(fx, 25, 3, 3); Corner(fx + 25, 25, 3, 3); }
        // ── lid 28x6x16 at 0,28: boards along it, the bands carried over the top and down its front ──
        BoardBox(0, 28, 28, 6, 16);
        foreach (int b in bands)
        {
            Band(16 + b, 28, 16);          // over the top
            Band(16 + b, 44, 6);           // down the front
            Band(60 + b, 44, 6);           // and the back
        }
        foreach (int s in new[] { 0, 44 }) { Band(s + 4, 44, 6); Band(s + 10, 44, 6); }
        foreach (int fx in new[] { 16, 60 }) { Corner(fx, 44, 3, 3); Corner(fx + 25, 44, 3, 3); }
        Corner(16, 28, 3, 3); Corner(41, 28, 3, 3); Corner(16, 41, 3, 3); Corner(41, 41, 3, 3);
        // ── the lock 4x5x1 at 88,0: brass, a black keyhole ──
        Rect(88, 0, 10, 6, BRASS, 6);
        Rect(89, 1, 4, 5, BRASS, 4);
        P(90, 2, 30, 20, 10); P(91, 2, 30, 20, 10); P(90, 3, 30, 20, 10); P(91, 3, 30, 20, 10); P(90, 4, 30, 20, 10);
        P(89, 5, BRASS_DARK); P(92, 5, BRASS_DARK);
        // ── handle 1x1x6 at 88,8: iron ──
        Rect(88, 8, 14, 7, IRON, 6);
        // ── foot 2x1x2 at 88,16: brass ──
        Rect(88, 16, 8, 3, BRASS_DARK, 6);
        img.Save(dir + "\\entity\\ol_mayor_trunk.png", ImageFormat.Png);
    }

    static Bitmap Icon() { return new Bitmap(16, 16, PixelFormat.Format32bppArgb); }

    static void Key(string dir)
    {
        img = Icon();
        int[] hi = { 240, 210, 120 }, mid = { 206, 164, 70 }, lo = { 140, 100, 36 }, edge = { 84, 56, 18 };
        // the bow: a ring, top left
        int[,] ring = { {3,1},{4,1},{5,1},{2,2},{6,2},{1,3},{7,3},{1,4},{7,4},{1,5},{7,5},{2,6},{6,6},{3,7},{4,7},{5,7} };
        for (int i = 0; i < ring.GetLength(0); i++) P(ring[i, 0], ring[i, 1], edge);
        int[,] inner = { {3,2},{4,2},{5,2},{2,3},{6,3},{2,4},{6,4},{2,5},{6,5},{3,6},{4,6},{5,6} };
        for (int i = 0; i < inner.GetLength(0); i++) P(inner[i, 0], inner[i, 1], i < 5 ? hi : mid);
        // the shaft, down to the bottom right
        for (int k = 0; k < 8; k++) { P(6 + k, 6 + k, k < 3 ? hi : mid); P(7 + k, 6 + k, lo); P(6 + k, 7 + k, edge); }
        // the bit: teeth off the end
        P(11, 13, mid); P(10, 14, edge); P(12, 12, mid); P(11, 12, lo); P(13, 11, mid); P(12, 10, edge); P(14, 11, lo); P(13, 10, edge);
        P(10, 13, edge); P(12, 14, edge);
        img.Save(dir + "\\item\\ol_mayor_key.png", ImageFormat.Png);
    }

    static void Blessing(string dir)
    {
        img = Icon();
        int[] blue = { 40, 58, 140 }, blueDark = { 24, 34, 90 }, gold = { 232, 196, 84 }, goldDark = { 170, 132, 40 }, page = { 238, 230, 206 };
        // the cover
        for (int y = 2; y < 15; y++) for (int x = 3; x < 13; x++) P(x, y, Add(blue, rng.Next(-6, 7)));
        // the spine on the left, darker, with gold bands
        for (int y = 2; y < 15; y++) { P(2, y, blueDark); P(3, y, blueDark); }
        P(2, 4, gold); P(3, 4, gold); P(2, 12, gold); P(3, 12, gold);
        // pages showing on the right and bottom edges
        for (int y = 3; y < 15; y++) P(13, y, page);
        for (int x = 4; x < 14; x++) P(x, 15, page);
        // gold edging
        for (int x = 3; x < 13; x++) { P(x, 2, goldDark); P(x, 14, goldDark); }
        for (int y = 2; y < 15; y++) P(12, y, goldDark);
        // the town's seal: a gold circle with a little crown
        int[,] seal = { {7,6},{8,6},{9,6},{6,7},{10,7},{6,8},{10,8},{6,9},{10,9},{7,10},{8,10},{9,10} };
        for (int i = 0; i < seal.GetLength(0); i++) P(seal[i, 0], seal[i, 1], gold);
        P(7, 8, goldDark); P(8, 8, gold); P(9, 8, goldDark); P(8, 7, gold); P(7, 9, gold); P(9, 9, gold); P(8, 9, goldDark);
        P(7, 4, gold); P(8, 4, gold); P(9, 4, gold); P(7, 3, gold); P(9, 3, gold); P(8, 5, goldDark);
        img.Save(dir + "\\item\\mayoral_blessing.png", ImageFormat.Png);
    }

    static void Chair(string dir)
    {
        img = Icon();
        int[] oak = { 160, 112, 66 }, dark = { 104, 68, 36 }, red = { 170, 52, 42 }, redDark = { 118, 34, 28 };
        // the rocker: a curve along the bottom
        int[,] rocker = { {1,12},{2,13},{3,14},{4,14},{5,14},{6,14},{7,14},{8,14},{9,14},{10,14},{11,13},{12,13},{13,12},{14,11} };
        for (int i = 0; i < rocker.GetLength(0); i++) { P(rocker[i, 0], rocker[i, 1], oak); P(rocker[i, 0], rocker[i, 1] + 1, dark); }
        // legs up from the rocker to the seat
        for (int y = 10; y < 14; y++) { P(4, y, dark); P(11, y, dark); }
        // the seat and its red cushion
        for (int x = 3; x < 13; x++) { P(x, 9, oak); P(x, 10, dark); }
        for (int x = 4; x < 12; x++) { P(x, 8, red); P(x, 7, x % 3 == 0 ? redDark : red); }
        // the backrest, leaning back on the right, with slats
        for (int k = 0; k < 8; k++) { P(12 + k / 4, 8 - k, oak); P(13 + k / 4, 8 - k, dark); }
        P(13, 0, oak); P(14, 0, oak); P(15, 1, dark);
        // the armrest on a spindle
        for (int x = 4; x < 12; x++) P(x, 5, oak);
        for (int y = 6; y < 8; y++) P(4, y, dark);
        img.Save(dir + "\\item\\rocking_chair.png", ImageFormat.Png);
    }


    // "Old Faithful": a weathered dark-oak rod, a red thread-wound grip, brass ferrules, the line and hook hanging from
    // its tip (the cast picture has no line: it's out in the water)
    static void Rod(string dir, bool cast)
    {
        img = Icon();
        int[] oak = { 96, 62, 34 }, oakHi = { 140, 96, 56 }, oakDark = { 60, 38, 20 }, grip = { 150, 40, 34 }, gripDark = { 100, 26, 22 };
        int[] brass = { 214, 172, 74 }, line = { 214, 214, 206 }, hook = { 150, 150, 158 };
        for (int k = 0; k < 12; k++)
        {
            int x = 2 + k, y = 13 - k;
            bool handle = k < 4;
            bool ferrule = k == 4 || k == 8;
            int[] c = ferrule ? brass : handle ? (k % 2 == 0 ? grip : gripDark) : (k > 9 ? oakHi : oak);
            P(x, y, c);
            if (k < 7) P(x - 1, y, ferrule ? BRASS_DARK : handle ? gripDark : oakDark);   // thicker toward the handle
        }
        P(1, 14, oakDark); P(2, 14, oakDark);     // the butt
        P(14, 1, oakHi);                          // the tip
        if (!cast)
        {
            for (int y = 2; y < 12; y++) P(14, y, line);
            P(14, 12, hook); P(13, 13, hook); P(12, 12, hook);
        }
        img.Save(dir + "\\item\\" + (cast ? "old_faithful_cast" : "old_faithful") + ".png", ImageFormat.Png);
    }


    // a 16x16 icon from rows of letters, each letter a colour ('.' = clear), a little noise
    static void Map(string dir, string name, string[] rows, string keys, int[][] colors)
    {
        img = Icon();
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16 && x < rows[y].Length; x++)
        {
            int k = keys.IndexOf(rows[y][x]);
            if (k < 0) continue;
            int n = rng.Next(-5, 6);
            P(x, y, colors[k][0] + n, colors[k][1] + n, colors[k][2] + n);
        }
        img.Save(dir + "\\item\\" + name + ".png", ImageFormat.Png);
    }

    // the Ear Trumpet: a brass horn, its wide bell top left, the tube curling down to the ear piece
    static void Trumpet(string dir)
    {
        Map(dir, "ear_trumpet", new[] {
            "................",
            "..bbbb..........",
            ".bHHBBb.........",
            "bHkkkkBb........",
            "bBkkkkBb........",
            "bBkkkkBb........",
            ".bBBBBBBb.......",
            "..bbBBBBBb......",
            "....bbBBBBb.....",
            "......bBBBb.....",
            ".......bBBb.....",
            "........bBb..bb.",
            "........bBb.bHb.",
            ".........bBbBb..",
            "..........bBb...",
            "................" }, "bBHk",
            new[] { new[] { 140, 100, 36 }, new[] { 206, 164, 70 }, new[] { 244, 214, 126 }, new[] { 50, 34, 14 } });
    }

    // the Daylight Lantern: an old iron lantern with a warm, sunny glow
    static void Lantern(string dir)
    {
        Map(dir, "daylight_lantern", new[] {
            "................",
            ".......ii.......",
            "......i..i......",
            ".......ii.......",
            ".....iiiiii.....",
            "....iYYYYYYi....",
            "....iYWWWWYi....",
            "....iYWSSWYi....",
            "....iYWSSWYi....",
            "....iYWWWWYi....",
            "....iYYWWYYi....",
            "....iYYYYYYi....",
            ".....iiiiii.....",
            "......iiii......",
            "................",
            "................" }, "iYWS",
            new[] { new[] { 70, 72, 80 }, new[] { 236, 176, 60 }, new[] { 255, 226, 140 }, new[] { 255, 250, 220 } });
    }

    // the Cod Cannon: a brass barrel on a wooden stock, a cod's tail sticking out of the muzzle
    static void Cannon(string dir)
    {
        Map(dir, "cod_cannon", new[] {
            "................",
            "............cc..",
            "...........cCCc.",
            "..........BBBBc.",
            ".........BHBBb..",
            "........BHBBb...",
            ".......BHBBb....",
            "......BBBBb.....",
            ".....wBBBb......",
            "....wwwbb.......",
            "...wwWww........",
            "..wwWww.........",
            ".wwww...........",
            ".www............",
            "................",
            "................" }, "cCBHbwW",
            new[] { new[] { 150, 128, 96 }, new[] { 196, 176, 140 }, new[] { 206, 164, 70 }, new[] { 244, 214, 126 }, new[] { 140, 100, 36 }, new[] { 104, 66, 34 }, new[] { 140, 96, 56 } });
    }

    public static void Make(string dir)
    {
        Trunk(dir);
        Key(dir);
        Blessing(dir);
        Chair(dir);
        Rod(dir, false);
        Rod(dir, true);
        Trumpet(dir);
        Lantern(dir);
        Cannon(dir);
    }
}
'@
[OlMayorThings]::Make((Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures')).Path)
'saved'
