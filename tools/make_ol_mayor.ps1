# Draws the Ol' Mayor and his rocking chair (textures/entity/ol_mayor.png, 128x64) for client/OlMayorModel: a kind,
# wrinkled old face with rosy cheeks, round gold spectacles and bushy white brows; bald on top with a white fringe round
# the sides and back; a big white beard with grey strands; a red plaid flannel shirt (the sleeves, the back, above the
# bib) under faded denim overalls (the bib with a pocket and brass buttons, the straps over his shoulders, the legs);
# old hands; brown work boots. The chair: warm oak with a darker grain, a quilted red leather cushion.
# The boxes below match OlMayorModel's texOffs and sizes (u, v, w, h, d).
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class OlMayorTex
{
    static Bitmap img;
    static Random rng = new Random(1906);
    static int Cl(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int)v; }
    static void P(int x, int y, int r, int g, int b) { if (x >= 0 && x < 128 && y >= 0 && y < 64) img.SetPixel(x, y, Color.FromArgb(255, Cl(r), Cl(g), Cl(b))); }
    static void P(int x, int y, int[] c) { P(x, y, c[0], c[1], c[2]); }
    static void Rect(int x, int y, int w, int h, int[] c, int noise)
    {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) { int n = rng.Next(-noise, noise + 1); P(x + i, y + j, c[0] + n, c[1] + n, c[2] + n); }
    }
    static int[] Add(int[] c, int k) { return new[] { c[0] + k, c[1] + k, c[2] + k }; }
    // a box's six faces: top lighter, bottom darker
    static void Box(int u, int v, int w, int h, int d, int[] c, int noise)
    {
        Rect(u + d, v, w, d, Add(c, 14), noise);
        Rect(u + d + w, v, w, d, Add(c, -12), noise);
        Rect(u, v + d, d, h, Add(c, -6), noise);
        Rect(u + d, v + d, w, h, c, noise);
        Rect(u + d + w, v + d, d, h, Add(c, -8), noise);
        Rect(u + 2 * d + w, v + d, w, h, Add(c, -4), noise);
    }
    // red flannel: dark stripes every 4 pixels each way, darker still where they cross
    static void Plaid(int x, int y, int w, int h)
    {
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++)
        {
            int px = x + i, py = y + j;
            bool a = px % 4 == 0, b = py % 4 == 0;
            int n = rng.Next(-5, 6);
            if (a && b) P(px, py, 70 + n, 20 + n, 20 + n);
            else if (a || b) P(px, py, 120 + n, 30 + n, 28 + n);
            else if ((px + py) % 4 == 2) P(px, py, 196 + n, 76 + n, 64 + n);
            else P(px, py, 172 + n, 48 + n, 42 + n);
        }
    }
    // oak with a darker grain running along it
    static void Wood(int u, int v, int w, int h, int d)
    {
        int[] oak = { 150, 104, 62 };
        Box(u, v, w, h, d, oak, 6);
        int fw = 2 * (d + w), fh = d + h;
        for (int j = 0; j < fh; j++) for (int i = 0; i < fw; i++)
            if (rng.Next(7) == 0) P(u + i, v + j, 112, 74, 42);
    }

    public static void Make(string dir)
    {
        img = new Bitmap(128, 64, PixelFormat.Format32bppArgb);
        int[] skin = { 226, 178, 146 }, skinShade = { 196, 146, 116 }, rosy = { 222, 132, 120 };
        int[] white = { 238, 238, 232 }, whiteShade = { 204, 204, 198 }, grey = { 170, 170, 166 };
        int[] denim = { 70, 100, 146 }, denimDark = { 52, 76, 116 }, denimLight = { 104, 134, 176 };
        int[] brass = { 214, 176, 80 }, gold = { 204, 170, 84 }, eye = { 46, 70, 96 };
        int[] boot = { 92, 60, 36 }, bootDark = { 62, 40, 24 }, leather = { 152, 54, 44 }, leatherDark = { 112, 36, 30 };

        // ── head 8x8x8 at 0,0: bald on top, a white fringe round the sides and back, his face in front ──
        Box(0, 0, 8, 8, 8, skin, 4);
        Rect(8, 0, 8, 8, skin, 3);
        P(10, 2, 238, 196, 166); P(11, 3, 238, 196, 166); P(12, 2, 238, 196, 166);      // a shine on his bald head
        Rect(24, 11, 8, 5, white, 6);                                                   // the fringe, round the back
        Rect(0, 11, 8, 5, white, 6); Rect(16, 11, 8, 5, white, 6);                       // ...and the sides
        Rect(0, 10, 3, 1, white, 6); Rect(21, 10, 3, 1, white, 6);
        P(3, 12, skinShade); P(4, 12, rosy); P(19, 12, rosy); P(20, 12, skinShade);      // ears
        // the face: wrinkles, bushy brows, round gold spectacles, a big nose, rosy cheeks
        P(9, 8, skinShade); P(10, 8, skinShade); P(13, 8, skinShade); P(14, 8, skinShade);
        P(9, 9, skinShade); P(14, 9, skinShade);
        Rect(8, 10, 3, 1, white, 4); Rect(13, 10, 3, 1, white, 4);
        P(8, 11, gold); P(9, 11, 240, 236, 226); P(10, 11, eye); P(11, 11, gold);
        P(12, 11, gold); P(13, 11, eye); P(14, 11, 240, 236, 226); P(15, 11, gold);
        P(9, 12, gold); P(10, 12, gold); P(13, 12, gold); P(14, 12, gold);
        P(11, 12, 214, 150, 124); P(12, 12, 214, 150, 124);
        P(8, 12, rosy); P(15, 12, rosy);
        Rect(8, 13, 8, 3, white, 6);                                                     // (under the beard)
        // ── beard 8x7x2 at 32,0: big and white, a moustache on top, grey strands, ragged at the bottom ──
        Box(32, 0, 8, 7, 2, white, 8);
        Rect(34, 2, 8, 1, white, 3);
        P(37, 3, 214, 206, 200); P(38, 3, 214, 206, 200);                                // his mouth, a shadow under the moustache
        for (int y = 3; y < 9; y++) for (int x = 34; x < 42; x++) if (rng.Next(5) == 0) P(x, y, whiteShade);
        for (int x = 34; x < 42; x++) if (rng.Next(3) == 0) P(x, 8, grey);
        // ── body 8x12x4 at 0,16: plaid shirt, overalls from the chest down, straps over the shoulders ──
        Plaid(0, 16, 24, 16);
        Rect(4, 23, 8, 9, denim, 5);                                                     // the bib, front
        Rect(5, 25, 6, 3, denimDark, 3);                                                 // its pocket
        for (int x = 5; x < 11; x++) P(x, 25, denimLight);
        Rect(5, 20, 1, 3, denim, 3); Rect(10, 20, 1, 3, denim, 3);                       // straps, front
        P(5, 23, brass); P(10, 23, brass);                                               // brass buttons
        Rect(16, 27, 8, 5, denim, 5);                                                    // the overalls' back, low
        for (int i = 0; i < 7; i++) { P(17 + i, 20 + i, denim); P(22 - i, 20 + i, denim); } // straps crossing on his back
        Rect(0, 28, 4, 4, denim, 4); Rect(12, 28, 4, 4, denim, 4);                       // sides, at the waist
        Rect(5, 16, 1, 4, denim, 3); Rect(10, 16, 1, 4, denim, 3);                       // straps over the shoulders
        // ── arms 4x12x4 at 24,16 and 40,16: plaid sleeves, old hands at the ends ──
        foreach (int u in new[] { 24, 40 })
        {
            Plaid(u, 16, 16, 16);
            Rect(u, 28, 16, 4, skin, 5);
            for (int x = u; x < u + 16; x++) P(x, 28, 150, 40, 36);                      // the cuff
            Rect(u + 8, 16, 4, 4, skin, 5);                                              // (the hand's end)
            P(u + 5, 30, skinShade); P(u + 6, 31, skinShade);
        }
        // ── thighs 4x6x4 at 0,32 / 16,32 and shins 4x9x4 at 32,32 / 48,32: faded denim, work boots ──
        foreach (int u in new[] { 0, 16 })
        {
            Box(u, 32, 4, 6, 4, denim, 6);
            for (int y = 36; y < 42; y++) if (rng.Next(2) == 0) P(u + 6, y, denimLight);
        }
        foreach (int u in new[] { 32, 48 })
        {
            Box(u, 32, 4, 9, 4, denim, 6);
            Rect(u, 36, 16, 1, denimLight, 3);                                           // a knee worn pale
            Rect(u, 41, 16, 4, boot, 5);
            for (int x = u; x < u + 16; x++) P(x, 44, bootDark);
            Rect(u + 8, 32, 4, 4, bootDark, 3);                                          // the sole
            P(u + 5, 41, 180, 150, 90); P(u + 6, 41, 180, 150, 90);                     // laces
        }
        // ── the chair: oak everywhere, a quilted red leather cushion ──
        Wood(64, 0, 1, 1, 12);      // rocker
        Wood(64, 14, 1, 1, 4);      // rocker ends
        Wood(76, 14, 1, 7, 1);      // legs
        Wood(64, 22, 12, 2, 12);    // seat
        Wood(112, 0, 1, 18, 1);     // backrest uprights
        Wood(64, 48, 10, 2, 1);     // slats
        Wood(64, 52, 12, 2, 2);     // top rail
        Wood(96, 36, 2, 1, 10);     // armrests
        Wood(116, 0, 1, 5, 1);      // spindles
        Box(0, 48, 10, 1, 10, leather, 6);
        for (int j = 0; j < 10; j++) for (int i = 0; i < 10; i++)
            if ((i + j) % 4 == 0) P(10 + i, 48 + j, leatherDark);                        // quilting on top
        P(12, 50, brass); P(17, 55, brass); P(12, 55, brass); P(17, 50, brass);          // buttons
        img.Save(dir + "\\ol_mayor.png", ImageFormat.Png);
    }
}
'@
[OlMayorTex]::Make((Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\entity')).Path)
'saved'
