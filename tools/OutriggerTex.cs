// Paints the Outrigger Canoe (client/OutriggerCanoeModel, Boats.md): textures/entity/outrigger_canoe.png (1024 x 1024,
// the BoatKit layout at 4x), outrigger_canoe_glow.png (nothing glows: left clear) and textures/item/outrigger_canoe.png
// (32 x 32). Part of BoatTex (compiled with tools/BoatTex.cs and tools/BloodDecorTex.cs): tools/make_outrigger.ps1
// runs MakeOutrigger only, so no other boat's texture is rewritten.
using System;
using System.Drawing;

public static partial class BoatTex
{
    // the hull side: dark koa with a red-brown grain, a band of carved triangles inlaid pale under the gunwale, a
    // darker waterline and a weed-stained bottom
    static Color CanoeSide(double x, double y)
    {
        double a = Math.Abs(x);
        double topY = -4 - (a > 13 ? Math.Round((a - 13) / 2.5) : 0);
        if (y >= 0.6) return Mix(Rgb(52, 34, 24), Rgb(48, 64, 40), 0.35 * Fbm(x * 0.4, y, 300));
        if (y >= 0.0) return Rgb(30, 20, 16);
        double grain = Fbm(x * 0.18, y * 3.0, 301);
        Color c = Mix(Rgb(92, 48, 28), Rgb(150, 82, 46), grain);
        if (Math.Sin(x * 0.9 + y * 5.0 + grain * 4) > 0.93) c = Mul(c, 0.8);
        // the carved band: a row of triangles, points up, pale hau wood in the dark koa
        double by = y - (topY + 0.9);
        if (by >= 0 && by < 1.6)
        {
            double fx = ((x + 300) % 2.0) / 2.0;
            double edge = Math.Abs(fx - 0.5) * 2 * 1.6;   // 0 at the middle, 1.6 at the edges
            c = by > edge * 0.95 ? Rgb(222, 196, 150) : Rgb(70, 34, 20);
        }
        if (y > topY + 2.7 && y < topY + 3.0) c = Rgb(206, 176, 128);
        return c;
    }

    public static string MakeOutrigger(string entityDir, string itemDir)
    {
        const string name = "outrigger_canoe";
        img = new Color[N, N];
        glow = new bool[N, N];
        glowColor = new Color[N, N];
        Style st = Make(name);
        st.Side = CanoeSide;
        st.Wood = Rgb(206, 178, 132);       // hau: the pale beams, float and strake
        st.DarkWood = Rgb(110, 58, 32);     // koa
        st.Bottom = Rgb(46, 32, 24);
        Common(st);
        // WOOD: pale hau wood, long grain
        Zone(128, 84, 64, 32, (u, v) => Mul(Mix(Rgb(196, 166, 118), Rgb(226, 202, 156), Fbm(u * 0.25, v * 2.5, 310)), 0.94 + 0.08 * Math.Sin(v * 4.0)), false);
        // DARKWOOD: polished koa, red-brown with a curly figure
        Zone(192, 84, 64, 32, (u, v) =>
        {
            double f = Fbm(u * 0.3, v * 0.9, 311);
            Color c = Mix(Rgb(84, 42, 22), Rgb(150, 80, 42), f);
            if (Math.Sin(u * 1.7 + f * 6.0) > 0.9) c = Mix(c, Rgb(186, 110, 58), 0.5);
            return c;
        }, false);
        // DECK: koa floorboards along the hull
        Zone(0, 116, 128, 32, (u, v) => Planks(Rgb(120, 66, 36), u, v, 2.0, 312, 0.6), false);
        // ROPE: sennit, braided coconut fibre, warm brown, a herringbone twist
        Zone(48, 68, 16, 16, (u, v) =>
        {
            double t = ((u + (Math.Floor(v * 2) % 2 == 0 ? v : -v)) * 2.2) % 1.0;
            if (t < 0) t += 1.0;
            return t < 0.45 ? Rgb(120, 82, 46) : Rgb(170, 126, 76);
        }, false);
        // LEATHER: woven pandanus mats on the seats, a checker weave
        Zone(128, 20, 40, 24, (u, v) => Weave(u, v, Rgb(206, 176, 110), Rgb(176, 140, 82), 313), false);
        // CANVAS: the crab-claw sail, woven pandanus in long strips with a darker border weave every few strips
        Zone(0, 84, 64, 32, (u, v) =>
        {
            Color c = Weave(u, v, Rgb(222, 196, 140), Rgb(190, 160, 104), 314);
            if ((u % 8.0) < 0.6) c = Mul(c, 0.78);
            if ((v % 12.0) < 0.5) c = Rgb(150, 70, 40);
            return c;
        }, false);
        // BONE: shell inlay (the tiki's eyes and teeth)
        Zone(192, 148, 32, 32, (u, v) => Mix(Rgb(236, 230, 214), Rgb(255, 252, 244), Fbm(u, v, 315)), false);
        // RED: hibiscus petals; GOLD: plumeria yellow; WHITE: white blossoms (and the fishing line); ACCENT: green leaves
        Zone(192, 32, 32, 12, (u, v) => Mix(Rgb(200, 26, 48), Rgb(255, 86, 96), Fbm(u * 1.2, v * 1.2, 316)), false);
        Zone(224, 32, 32, 12, (u, v) => Mix(Rgb(250, 196, 40), Rgb(255, 236, 140), Fbm(u * 1.2, v * 1.2, 317)), false);
        Zone(64, 84, 64, 32, (u, v) => Mix(Rgb(236, 236, 230), Rgb(255, 255, 255), Fbm(u, v, 318)), false);
        Zone(96, 68, 32, 16, (u, v) => Mix(Rgb(40, 120, 50), Rgb(96, 176, 74), Fbm(u * 0.8, v * 1.6, 319)), false);
        // OLDWOOD: the coconut-shell bailer, hairy brown
        Zone(128, 148, 64, 32, (u, v) => Mix(Rgb(70, 46, 26), Rgb(120, 84, 50), Fbm(u * 2.0, v * 2.0, 320)), false);
        Save(img, N, N, System.IO.Path.Combine(entityDir, name + ".png"), (x, y) => true);
        // nothing on it glows: an empty glow layer for the renderer's second pass
        Save(img, N, N, System.IO.Path.Combine(entityDir, name + "_glow.png"), (x, y) => false);
        CanoeIcon();
        Save(icon, 32, 32, System.IO.Path.Combine(itemDir, name + ".png"), (x, y) => true);
        return "saved";
    }

    // an over-under weave of flat strips
    static Color Weave(double u, double v, Color light, Color dark, int seed)
    {
        int cu = (int)Math.Floor(u * 1.5), cv = (int)Math.Floor(v * 1.5);
        bool over = (cu + cv) % 2 == 0;
        double along = over ? (u * 1.5) % 1.0 : (v * 1.5) % 1.0;
        Color c = over ? light : Mix(light, dark, 0.45);
        if (along < 0.12 || along > 0.88) c = dark;
        return Mul(c, 0.94 + 0.1 * Hash(cu, cv, seed));
    }

    // the item icon: from the side, the dark koa canoe with its upswept ends and tiki bow, the pale float below on its
    // crossbeams, the crab-claw sail over it, a lei of red and yellow at the bow
    static void CanoeIcon()
    {
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) icon[x, y] = Clear;
        Color koa = Rgb(126, 66, 36), koaD = Rgb(84, 42, 22), hau = Rgb(222, 196, 150), sail = Rgb(226, 198, 140), sailD = Rgb(180, 146, 92);
        Color spar = Rgb(196, 166, 118), red = Rgb(220, 40, 60), yellow = Rgb(250, 206, 60), green = Rgb(60, 150, 60), band = Rgb(222, 196, 150);
        // the sail: a V from the mast foot, hollow along the top
        for (int y = 2; y <= 20; y++) for (int x = 4; x <= 27; x++)
        {
            double cx = x - 15.5, up = 21 - y;
            double edge = Math.Abs(cx) * 1.45;
            double topCut = 19 - 5 * (1 - (cx / 12) * (cx / 12));
            if (up >= edge && up <= topCut && Math.Abs(cx) <= 12) IP(x, y, (x + y) % 4 == 0 ? sailD : sail);
        }
        for (int i = 0; i <= 12; i++) { IP(15 - i, 21 - (int)Math.Round(i * 1.45), spar); IP(16 + i, 21 - (int)Math.Round(i * 1.45), spar); }
        IRect(15, 12, 16, 21, spar);
        // the float and its crossbeams, below and behind
        IRect(5, 27, 26, 28, hau); IP(4, 27, hau); IP(27, 27, hau);
        for (int y = 22; y <= 26; y++) { IP(10, y, spar); IP(21, y, spar); }
        // the hull: dark koa, a pale carved band, ends sweeping up into posts
        for (int x = 2; x <= 29; x++)
        {
            double t = Math.Abs(x - 15.5) / 13.5;
            int top = 22 - (int)Math.Round(t > 0.6 ? (t - 0.6) * 9 : 0);
            int bot = 25 - (t > 0.7 ? 1 : 0);
            for (int y = top; y <= bot; y++) IP(x, y, y == top ? koaD : y == top + 1 ? band : koa);
            IP(x, bot + 1, Rgb(40, 24, 16));
        }
        IRect(29, 15, 30, 19, koaD); IRect(1, 17, 2, 19, koaD);
        // the tiki head on the bow post: eyes and a mouth
        IRect(28, 13, 31, 16, koa); IP(30, 14, Rgb(240, 236, 220)); IP(30, 15, Rgb(30, 20, 16));
        // the lei
        IP(28, 17, red); IP(29, 18, yellow); IP(30, 17, red); IP(31, 18, green); IP(29, 16, yellow);
        Outline();
    }
}
