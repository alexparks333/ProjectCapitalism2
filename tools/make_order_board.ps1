# Draws the Order Board's texture (textures/block/order_board.png, 128x128: 8 pixels to one model unit's UV) for
# models/block/order_board.json (OrderBoard.md). The pieces, in pixels:
#  - (0,0)-(64,32) cork; (64,0)-(96,32) oak planks; (96,0)-(128,32) dark oak (posts, frame);
#  - (0,32)-(96,48) the hanging sign: "ORDERS" in big dark letters on pale wood;
#  - (0,48)-(32,80) red roof shingles; (32,48)-(48,64) a lantern's glass and bars; (48,48)-(52,64) chain;
#    (56,48)-(72,64) a stack of paper (its edges); (72,48)-(80,56) an ink pot; pins: (80,48) red, (84,48) blue, (88,48) brass;
#  - (0,80)-(128,94): eight paper notes, 16x14 each, with scribbled writing and a little picture on most (a loaf, a sword,
#    a fish, a carrot, a bag, a bottle, a book); the last is a Big Order on gold-edged paper with a star.
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class OrderBoardTex
{
    const int S = 128;
    static Bitmap img;
    static Random rng = new Random(47);
    static int Cl(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int)v; }
    static void P(int x, int y, int r, int g, int b) { if (x >= 0 && x < S && y >= 0 && y < S) img.SetPixel(x, y, Color.FromArgb(255, Cl(r), Cl(g), Cl(b))); }
    static void P(int x, int y, int[] c) { P(x, y, c[0], c[1], c[2]); }
    static void Rect(int x, int y, int w, int h, int[] c, int noise)
    {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int n = rng.Next(-noise, noise + 1); P(x + i, y + j, c[0] + n, c[1] + n, c[2] + n); }
    }

    static readonly string[] O = { "111", "101", "101", "101", "111" };
    static readonly string[] R = { "110", "101", "110", "101", "101" };
    static readonly string[] D = { "110", "101", "101", "101", "110" };
    static readonly string[] E = { "111", "100", "110", "100", "111" };
    static readonly string[] Sg = { "111", "100", "111", "001", "111" };
    static void Letter(string[] g, int x, int y, int scale, int[] c)
    {
        for (int j = 0; j < 5; j++) for (int i = 0; i < 3; i++) if (g[j][i] == '1') Rect(x + i * scale, y + j * scale, scale, scale, c, 0);
    }

    // planks running across, with seams and grain
    static void Planks(int x0, int y0, int w, int h, int[] c, int plank)
    {
        Rect(x0, y0, w, h, c, 7);
        for (int y = y0; y < y0 + h; y++)
        {
            if ((y - y0) % plank == plank - 1) for (int x = x0; x < x0 + w; x++) P(x, y, c[0] - 45, c[1] - 35, c[2] - 25);
            else if (rng.Next(3) == 0) { int x = x0 + rng.Next(w); int len = 2 + rng.Next(6); for (int i = 0; i < len && x + i < x0 + w; i++) P(x + i, y, c[0] - 18, c[1] - 14, c[2] - 10); }
        }
    }

    // a note: paper, a darker edge, scribbled lines; `pic` 0 none, 1 loaf, 2 sword, 3 fish, 4 carrot, 5 bag, 6 bottle, 7 book
    static void Note(int x, int y, int[] paper, int pic, bool big)
    {
        int w = 16, h = 14;
        Rect(x, y, w, h, paper, 5);
        int[] edge = big ? new[] { 212, 160, 32 } : new[] { paper[0] - 30, paper[1] - 30, paper[2] - 34 };
        for (int i = 0; i < w; i++) { P(x + i, y, edge); P(x + i, y + h - 1, edge); }
        for (int j = 0; j < h; j++) { P(x, y + j, edge); P(x + w - 1, y + j, edge); }
        if (big) for (int i = 1; i < w - 1; i++) P(x + i, y + 1, 236, 196, 70);
        int[] ink = { 64, 54, 44 };
        // a name line at the top, then writing
        for (int i = 3; i < 9; i++) P(x + i, y + 3, ink);
        for (int yy = y + 6; yy < y + h - 2; yy += 2)
        {
            int end = x + w - 3 - (pic != 0 && yy < y + 11 ? 6 : 0) - rng.Next(3);
            for (int xx = x + 2; xx < end; xx++) if (rng.Next(5) > 0) P(xx, yy, ink);
        }
        int px = x + w - 7, py = y + 5;
        switch (pic)
        {
            case 1: Rect(px, py + 2, 5, 3, new[] { 196, 136, 60 }, 6); Rect(px + 1, py + 1, 3, 1, new[] { 220, 166, 84 }, 4); break;
            case 2: for (int i = 0; i < 5; i++) P(px + i, py + 4 - i, 200, 200, 210); P(px, py + 4, 110, 70, 40); P(px + 1, py + 4, 110, 70, 40); P(px, py + 3, 150, 150, 160); P(px + 1, py + 5, 150, 150, 160); break;
            case 3: Rect(px, py + 2, 4, 2, new[] { 80, 140, 190 }, 6); P(px + 4, py + 1, 70, 120, 170); P(px + 4, py + 4, 70, 120, 170); P(px + 1, py + 2, 20, 20, 20); break;
            case 4: for (int i = 0; i < 4; i++) { P(px + i, py + 1 + i, 236, 128, 30); P(px + i + 1, py + 1 + i, 220, 110, 24); } P(px, py, 70, 160, 50); P(px - 1, py, 70, 160, 50); break;
            case 5: Rect(px, py + 2, 5, 4, new[] { 160, 40, 60 }, 6); P(px + 1, py + 1, 120, 30, 40); P(px + 3, py + 1, 120, 30, 40); P(px + 2, py, 120, 30, 40); break;
            case 6: Rect(px + 1, py + 2, 3, 4, new[] { 170, 60, 170 }, 8); P(px + 2, py + 1, 200, 200, 210); P(px + 2, py, 140, 100, 60); break;
            case 7: Rect(px, py + 1, 5, 5, new[] { 120, 50, 40 }, 6); for (int j = 1; j < 6; j++) P(px + 4, py + j, 230, 220, 200); break;
        }
        if (big)
        {
            int[] gold = { 230, 170, 20 };
            P(x + 3, y + 10, gold); P(x + 2, y + 11, gold); P(x + 3, y + 11, gold); P(x + 4, y + 11, gold); P(x + 3, y + 12, gold);
        }
    }

    public static void Make(string dir)
    {
        img = new Bitmap(S, S, PixelFormat.Format32bppArgb);
        // cork: warm brown, flecks darker and lighter, a few old pin holes
        Rect(0, 0, 64, 32, new[] { 186, 138, 84 }, 9);
        for (int i = 0; i < 380; i++) P(rng.Next(64), rng.Next(32), 152, 108, 62);
        for (int i = 0; i < 160; i++) P(rng.Next(64), rng.Next(32), 212, 166, 112);
        for (int i = 0; i < 14; i++) P(rng.Next(64), rng.Next(32), 90, 60, 34);
        // oak and dark oak
        Planks(64, 0, 32, 32, new[] { 162, 120, 72 }, 8);
        Planks(96, 0, 32, 32, new[] { 96, 64, 36 }, 8);
        // the sign
        Planks(0, 32, 96, 16, new[] { 226, 200, 150 }, 16);
        for (int x = 0; x < 96; x++) { P(x, 32, 150, 110, 64); P(x, 47, 120, 84, 44); }
        for (int y = 32; y < 48; y++) { P(0, y, 150, 110, 64); P(95, y, 120, 84, 44); }
        int[] dark = { 58, 36, 20 };
        int lx = 24;
        foreach (string[] g in new[] { O, R, D, E, R, Sg }) { Letter(g, lx, 35, 2, dark); lx += 8; }
        // roof shingles: rows of tiles, each a little different
        for (int row = 0; row < 8; row++)
        {
            int y = 48 + row * 4;
            for (int col = -1; col < 8; col++)
            {
                int x = col * 4 + (row % 2) * 2;
                int k = rng.Next(-14, 15);
                Rect(Math.Max(0, x), y, Math.Min(4, 32 - Math.Max(0, x)) - (x < 0 ? 0 : 0), 4, new[] { 160 + k, 54 + k / 2, 42 + k / 3 }, 5);
                for (int j = 0; j < 4; j++) if (x + 3 >= 0 && x + 3 < 32) P(x + 3, y + j, 96, 30, 24);
            }
            for (int x = 0; x < 32; x++) P(x, y + 3, 100, 32, 26);
        }
        // a lantern: warm glass between black bars
        Rect(32, 48, 16, 16, new[] { 255, 214, 110 }, 14);
        for (int i = 0; i < 16; i++) { P(32 + i, 48, 30, 30, 34); P(32 + i, 63, 30, 30, 34); P(32, 48 + i, 30, 30, 34); P(47, 48 + i, 30, 30, 34); P(39, 48 + i, 40, 40, 44); P(40, 48 + i, 40, 40, 44); }
        Rect(36, 53, 8, 6, new[] { 255, 244, 190 }, 6);
        // chain links
        for (int y = 48; y < 64; y++) { bool link = (y / 2) % 2 == 0; P(48, y, link ? 70 : 50, link ? 70 : 50, 76); P(49, y, 90, 90, 98); P(50, y, 70, 70, 76); P(51, y, 50, 50, 56); }
        // a stack of paper, seen from the side
        for (int y = 48; y < 64; y++) for (int x = 56; x < 72; x++) P(x, y, y % 2 == 0 ? 236 : 214, y % 2 == 0 ? 230 : 206, y % 2 == 0 ? 214 : 190);
        // an ink pot
        Rect(72, 48, 8, 8, new[] { 30, 30, 60 }, 8);
        P(73, 49, 90, 90, 140); P(74, 49, 90, 90, 140);
        // pins
        Rect(80, 48, 4, 4, new[] { 206, 40, 40 }, 6); P(80, 48, 250, 150, 150);
        Rect(84, 48, 4, 4, new[] { 46, 86, 210 }, 6); P(84, 48, 160, 190, 250);
        Rect(88, 48, 4, 4, new[] { 200, 164, 60 }, 6); P(88, 48, 250, 230, 150);
        // the notes
        int[][] papers = { new[] { 243, 235, 210 }, new[] { 249, 247, 238 }, new[] { 246, 224, 216 }, new[] { 228, 240, 222 },
            new[] { 243, 235, 210 }, new[] { 249, 247, 238 }, new[] { 236, 230, 246 }, new[] { 250, 232, 160 } };
        int[] pics = { 1, 2, 3, 0, 4, 5, 7, 6 };
        for (int i = 0; i < 8; i++) Note(i * 16, 80, papers[i], pics[i], i == 7);
        img.Save(dir + "\\order_board.png", ImageFormat.Png);
    }
}
'@
[OrderBoardTex]::Make((Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\block')).Path)
'saved'
