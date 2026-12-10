# Draws Grandpa Phoenix on his ammo crate (textures/entity/grandpa_phoenix.png, 128x64) for client/GrandpaPhoenixModel.
# An original old soldier (Cases.md): a weathered tan face with white stubble, white brows, a missing tooth and tinted
# aviators pushed up under a black knit balaclava rolled up like a beanie; a tan scarf; a sun-bleached olive tactical
# vest with pouches and a bandolier of brass keys over a stained white tank top; bare arms (an orange bird tattoo on
# one) with fingerless gloves; desert camo cargo pants; cracked black boots. The crate: olive drab with a stencilled
# number, dark metal corners and latches. The key: brass.
# The boxes below match GrandpaPhoenixModel's texOffs and sizes (u, v, w, h, d).
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class PhoenixTex
{
    static Bitmap img;
    static Random rng = new Random(1999);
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
    // desert camo: sand with brown and khaki blotches, over a whole box's area
    static void Camo(int x, int y, int w, int h)
    {
        int[] sand = { 196, 174, 132 }, khaki = { 156, 132, 92 }, brown = { 116, 92, 64 };
        Rect(x, y, w, h, sand, 5);
        for (int k = 0; k < w * h / 9; k++)
        {
            int bx = x + rng.Next(w), by = y + rng.Next(h);
            int[] c = rng.Next(3) == 0 ? brown : khaki;
            P(bx, by, c); if (rng.Next(2) == 0) P(bx + 1, by, c); if (rng.Next(2) == 0) P(bx, by + 1, c);
        }
    }

    public static void Make(string dir)
    {
        img = new Bitmap(128, 64, PixelFormat.Format32bppArgb);
        int[] skin = { 190, 142, 104 }, skinShade = { 160, 114, 82 }, stubble = { 214, 210, 204 }, stubbleDark = { 170, 164, 156 };
        int[] knit = { 34, 34, 38 }, knitLight = { 56, 56, 62 };
        int[] lens = { 70, 52, 30 }, frame = { 212, 176, 84 }, eye = { 40, 46, 40 }, white = { 236, 232, 222 };
        int[] tank = { 222, 216, 198 }, stain = { 190, 176, 140 };
        int[] olive = { 92, 100, 62 }, oliveDark = { 66, 74, 44 }, oliveLight = { 118, 126, 82 };
        int[] strap = { 92, 62, 38 }, brass = { 214, 176, 80 }, brassDark = { 160, 124, 50 };
        int[] scarf = { 200, 176, 128 }, scarfDark = { 168, 142, 98 };
        int[] glove = { 40, 38, 36 }, boot = { 36, 34, 32 }, bootCrack = { 70, 66, 60 };
        int[] tattoo = { 216, 96, 40 }, tattooDark = { 160, 60, 30 };
        int[] crate = { 84, 94, 56 }, crateDark = { 58, 66, 38 }, metal = { 60, 62, 60 }, stencil = { 214, 196, 120 };

        // ── head 8x8x8 at 0,0: weathered skin, white stubble on the jaw, the face in front ──
        Box(0, 0, 8, 8, 8, skin, 5);
        // stubble round the jaw (the bottom rows of every side) and under the chin
        for (int x = 0; x < 32; x++) for (int y = 14; y < 16; y++) if (rng.Next(3) != 0) P(x, y, rng.Next(2) == 0 ? stubble : stubbleDark);
        Rect(16, 0, 8, 8, stubbleDark, 8);
        P(1, 11, skinShade); P(2, 11, skinShade); P(1, 12, skinShade);                   // ears
        P(21, 11, skinShade); P(22, 11, skinShade); P(22, 12, skinShade);
        // the face (8..15, 8..15): aviators pushed up, white brows, eyes, a big nose, a grin with a gap
        Rect(9, 11, 2, 1, lens, 4); Rect(13, 11, 2, 1, lens, 4);
        P(8, 11, frame); P(11, 11, frame); P(12, 11, frame); P(15, 11, frame);
        Rect(9, 12, 2, 1, stubbleDark, 4); Rect(13, 12, 2, 1, stubbleDark, 4);          // bushy grey brows
        P(9, 13, white); P(10, 13, eye); P(13, 13, eye); P(14, 13, white);               // eyes
        P(11, 13, skinShade); P(12, 13, skinShade); P(11, 14, skinShade); P(12, 14, 150, 100, 72);   // nose
        P(10, 15, white); P(11, 15, white); P(12, 15, 20, 14, 12); P(13, 15, white);     // the grin, one tooth missing
        P(9, 14, skinShade); P(14, 14, skinShade);                                       // wrinkles
        // ── the balaclava, rolled up: 8x3x8 at 32,0: black knit, ribbed ──
        Box(32, 0, 8, 3, 8, knit, 4);
        for (int x = 32; x < 64; x++) for (int y = 8; y < 11; y++) if (x % 2 == 0) P(x, y, knitLight);
        for (int x = 40; x < 48; x++) for (int y = 0; y < 8; y++) if ((x + y) % 3 == 0) P(x, y, knitLight);
        // ── torso 8x12x4 at 0,16: a stained white tank top ──
        Box(0, 16, 8, 12, 4, tank, 5);
        Rect(4, 16, 8, 4, skin, 4);                                                      // neck / shoulders on top
        for (int k = 0; k < 10; k++) P(4 + rng.Next(8), 22 + rng.Next(10), stain);
        // ── the vest 8x9x4 at 24,16: olive, pouches, a bandolier of brass keys across the front ──
        Box(24, 16, 8, 9, 4, olive, 6);
        Rect(28, 26, 3, 3, oliveDark, 3); Rect(32, 26, 3, 3, oliveDark, 3);              // front pouches
        P(29, 26, oliveLight); P(33, 26, oliveLight);                                    // pouch flaps
        Rect(41, 22, 6, 4, oliveDark, 3);                                                // a pouch on the back
        Rect(31, 20, 2, 9, oliveDark, 2);                                                // the zip
        for (int i = 0; i < 8; i++)
        {
            // the bandolier: from his left shoulder down to his right hip
            int x = 28 + i, y = 20 + i;
            P(x, y, strap); P(x, y + 1, strap);
            if (i % 2 == 1) { P(x, y, brass); P(x, y + 1, brassDark); }
        }
        for (int i = 0; i < 8; i++) P(47 - i, 20 + i, strap);                            // ...and round the back
        // ── the scarf 9x2x5 at 64,20: tan, a darker check ──
        Box(64, 20, 9, 2, 5, scarf, 5);
        for (int x = 64; x < 92; x++) for (int y = 20; y < 27; y++) if ((x + y) % 3 == 0) P(x, y, scarfDark);
        // ── arms 4x12x4 at 48,16 (right) and 0,32 (left): bare and tanned, fingerless gloves ──
        foreach (int[] a in new[] { new[] { 48, 16 }, new[] { 0, 32 } })
        {
            int u = a[0], v = a[1];
            Box(u, v, 4, 12, 4, skin, 5);
            Rect(u, v + 4 + 9, 16, 3, glove, 3);                                         // gloves (the last 3 rows)
            Rect(u + 8, v, 4, 4, glove, 3);                                              // ...and the palm
            for (int x = u; x < u + 16; x += 2) P(x, v + 4 + 11, skinShade);             // fingers poking out
        }
        // the tattoo: an orange bird on his right upper arm (the outer side)
        P(48, 22, tattoo); P(49, 21, tattoo); P(50, 22, tattoo); P(51, 21, tattoo);
        P(49, 22, tattooDark); P(50, 23, tattooDark); P(49, 24, tattoo); P(50, 24, tattoo);
        // ── thighs 4x6x4 at 16,32 / 32,32 and shins 4x10x4 at 16,44 / 32,44: desert camo, cracked boots ──
        Camo(16, 32, 32, 10);
        Camo(16, 44, 32, 14);
        foreach (int u in new[] { 16, 32 })
        {
            Rect(u, 44 + 4 + 6, 16, 4, boot, 3);                                         // boots: the bottom 4 rows
            Rect(u + 8, 44, 4, 4, boot, 2);                                              // the sole
            P(u + 2, 55, bootCrack); P(u + 6, 56, bootCrack); P(u + 7, 55, bootCrack); P(u + 11, 56, bootCrack);
            P(u + 5, 54, 150, 130, 90); P(u + 6, 54, 150, 130, 90);                      // laces
            Rect(u + 4, 36, 4, 2, new[] { 140, 118, 82 }, 3);                            // a cargo pocket
        }
        // ── the ammo crate 14x8x10 at 64,0: olive drab, dark corners, latches, a stencilled number ──
        Box(64, 0, 14, 8, 10, crate, 5);
        for (int y = 10; y < 18; y++) { P(74, y, crateDark); P(87, y, crateDark); P(64, y, crateDark); P(111, y, crateDark); }
        Rect(74, 10, 14, 1, crateDark, 2);                                               // the lid's edge
        Rect(76, 11, 2, 2, metal, 3); Rect(84, 11, 2, 2, metal, 3);                      // latches
        // "7 62": stencil marks
        int sx = 77;
        foreach (int[] px in new[] { new[] { 0, 0 }, new[] { 1, 0 }, new[] { 2, 0 }, new[] { 2, 1 }, new[] { 1, 2 }, new[] { 1, 3 } }) P(sx + px[0], 14 + px[1], stencil);
        foreach (int[] px in new[] { new[] { 5, 0 }, new[] { 5, 1 }, new[] { 5, 2 }, new[] { 6, 2 }, new[] { 5, 3 }, new[] { 6, 3 }, new[] { 6, 0 } }) P(sx + px[0], 14 + px[1], stencil);
        foreach (int[] px in new[] { new[] { 8, 0 }, new[] { 9, 0 }, new[] { 9, 1 }, new[] { 8, 2 }, new[] { 8, 3 }, new[] { 9, 3 } }) P(sx + px[0], 14 + px[1], stencil);
        Rect(78, 4, 6, 1, metal, 2);                                                     // the handle on top
        // ── the key 1x1x3 at 112,0: brass ──
        Box(112, 0, 1, 1, 3, brass, 6);
        img.Save(dir + "\\grandpa_phoenix.png", ImageFormat.Png);
    }
}
'@
[PhoenixTex]::Make((Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\entity')).Path)
'saved'
