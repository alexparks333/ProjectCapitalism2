# SUPERSEDED by tools/make_bunker.ps1 (the crates are blocks now and every crate has its own key). This script would
# overwrite the Supply Key (case_key.png) with the old Case Key art, so it stops here. Kept only for reference.
Write-Output "Superseded: run tools/make_bunker.ps1 instead."; return
# Draws Grandpa Phoenix's crates and his Case Key (Cases.md), 16x16 item textures in textures/item:
#  supply_crate: an olive army crate, dark corners, a brass lock, a stencilled star
#  blood_crate: a dark red crate with crimson cracks glowing through, a black lock
#  purge_crate: a black crate with red and white hazard stripes
#  waterlogged_crate: grey-green sea-worn planks, barnacles and a strand of kelp
#  case_key: a brass key with an orange tag
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class CrateTex
{
    static Bitmap img;
    static Random rng;
    static int Cl(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int)v; }
    static void P(int x, int y, int[] c) { if (x >= 0 && x < 16 && y >= 0 && y < 16) img.SetPixel(x, y, Color.FromArgb(255, Cl(c[0]), Cl(c[1]), Cl(c[2]))); }
    static int[] Add(int[] c, int k) { return new[] { c[0] + k, c[1] + k, c[2] + k }; }
    static int[] N(int[] c, int noise) { int n = rng.Next(-noise, noise + 1); return Add(c, n); }

    // a crate seen a little from above: a lid (rows 2-5) and a front (rows 6-14), planks, dark outline, corner plates
    static void Crate(int[] wood, int[] dark, int[] corner, int[] lockC)
    {
        img = new Bitmap(16, 16, PixelFormat.Format32bppArgb);
        int[] outline = Add(dark, -30);
        for (int y = 2; y <= 14; y++) for (int x = 1; x <= 14; x++)
        {
            bool lid = y <= 5;
            int[] c = lid ? Add(wood, 18) : wood;
            if (!lid && (y - 6) % 3 == 2) c = dark;          // the gaps between planks
            if (lid && x % 4 == 0) c = Add(wood, 4);
            P(x, y, N(c, 6));
        }
        for (int x = 1; x <= 14; x++) { P(x, 2, outline); P(x, 14, outline); P(x, 6, dark); }
        for (int y = 2; y <= 14; y++) { P(1, y, outline); P(14, y, outline); }
        // corner plates
        foreach (int[] at in new[] { new[] { 2, 7 }, new[] { 12, 7 }, new[] { 2, 12 }, new[] { 12, 12 } })
        { P(at[0], at[1], corner); P(at[0] + 1, at[1], corner); P(at[0], at[1] + 1, corner); P(at[0] + 1, at[1] + 1, Add(corner, -20)); }
        // the lock
        P(7, 6, lockC); P(8, 6, lockC); P(7, 7, lockC); P(8, 7, Add(lockC, -30)); P(7, 8, Add(lockC, -40)); P(8, 8, Add(lockC, -40));
        P(7, 7, Add(lockC, -70));
    }

    static void Save(string dir, string name) { img.Save(dir + "\\" + name + ".png", ImageFormat.Png); }

    public static void Make(string dir)
    {
        rng = new Random(762);
        // supply: olive, a stencilled star on the front
        Crate(new[] { 92, 104, 60 }, new[] { 62, 70, 40 }, new[] { 70, 70, 66 }, new[] { 214, 176, 80 });
        int[] stencil = { 224, 206, 130 };
        P(7, 10, stencil); P(8, 10, stencil); P(6, 11, stencil); P(9, 11, stencil); P(7, 11, stencil); P(8, 11, stencil); P(7, 12, stencil); P(8, 12, stencil); P(7, 9, stencil); P(8, 9, stencil);
        P(5, 10, stencil); P(10, 10, stencil);
        Save(dir, "supply_crate");

        // blood moon: dark red, crimson cracks glowing through
        rng = new Random(13);
        Crate(new[] { 96, 26, 30 }, new[] { 58, 12, 16 }, new[] { 40, 30, 32 }, new[] { 40, 34, 36 });
        int[] glow = { 255, 60, 60 }, glowHot = { 255, 150, 130 };
        foreach (int[] p in new[] { new[] { 4, 9 }, new[] { 5, 10 }, new[] { 5, 11 }, new[] { 6, 12 }, new[] { 10, 9 }, new[] { 11, 10 }, new[] { 10, 11 }, new[] { 4, 4 }, new[] { 5, 4 }, new[] { 10, 3 }, new[] { 11, 4 } }) P(p[0], p[1], glow);
        P(5, 11, glowHot); P(11, 10, glowHot);
        Save(dir, "blood_crate");

        // purge: black, red and white hazard stripes across the front
        rng = new Random(66);
        Crate(new[] { 40, 40, 44 }, new[] { 22, 22, 26 }, new[] { 120, 120, 124 }, new[] { 200, 40, 36 });
        for (int x = 2; x <= 13; x++) for (int y = 10; y <= 11; y++)
            P(x, y, ((x + y) / 2) % 2 == 0 ? new[] { 214, 36, 32 } : new[] { 236, 236, 232 });
        Save(dir, "purge_crate");

        // waterlogged: grey-green sea-worn planks, barnacles, kelp
        rng = new Random(70);
        Crate(new[] { 104, 116, 100 }, new[] { 66, 78, 66 }, new[] { 96, 84, 66 }, new[] { 150, 120, 70 });
        int[] barnacle = { 214, 210, 196 }, kelp = { 58, 120, 48 }, kelpDark = { 36, 86, 30 };
        P(3, 9, barnacle); P(4, 13, barnacle); P(12, 10, barnacle); P(11, 13, barnacle); P(10, 4, barnacle);
        P(13, 5, kelp); P(13, 6, kelp); P(12, 7, kelpDark); P(13, 8, kelp); P(12, 9, kelp); P(13, 10, kelpDark); P(12, 11, kelp);
        Save(dir, "waterlogged_crate");

        // the Case Key: brass, a round bow, an orange tag on a string
        rng = new Random(5);
        img = new Bitmap(16, 16, PixelFormat.Format32bppArgb);
        int[] brass = { 222, 184, 86 }, brassDark = { 160, 120, 46 }, brassLight = { 250, 224, 140 }, tag = { 224, 102, 42 }, tagDark = { 160, 64, 24 };
        // the bow (a ring), top left
        foreach (int[] p in new[] { new[] { 3, 2 }, new[] { 4, 2 }, new[] { 5, 2 }, new[] { 2, 3 }, new[] { 6, 3 }, new[] { 2, 4 }, new[] { 6, 4 }, new[] { 2, 5 }, new[] { 6, 5 }, new[] { 3, 6 }, new[] { 4, 6 }, new[] { 5, 6 } }) P(p[0], p[1], brass);
        P(3, 2, brassLight); P(2, 3, brassLight); P(6, 5, brassDark); P(5, 6, brassDark);
        // the shaft, down to the bottom right
        for (int i = 0; i < 7; i++) { P(6 + i, 6 + i, brass); P(7 + i, 6 + i, brassDark); }
        // the bit (teeth)
        P(11, 12, brass); P(10, 13, brass); P(11, 13, brassDark); P(12, 14, brass); P(13, 13, brassDark);
        P(9, 11, brass); P(8, 12, brassDark);
        // the tag, hanging from the bow
        P(4, 7, new[] { 90, 70, 50 }); P(4, 8, new[] { 90, 70, 50 });
        for (int y = 9; y <= 12; y++) for (int x = 2; x <= 5; x++) P(x, y, (x == 5 || y == 12) ? tagDark : tag);
        P(3, 10, new[] { 250, 230, 200 });
        Save(dir, "case_key");
    }
}
'@
[CrateTex]::Make((Resolve-Path (Join-Path $PSScriptRoot '..\src\main\resources\assets\capitalism\textures\item')).Path)
'saved'
