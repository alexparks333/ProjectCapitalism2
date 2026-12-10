# Draws Grandpa Phoenix's crate-only things (Cases.md, cases/WeaponSkins, client/WingsLayer):
#  - the weapon skins, each its OWN weapon (not a recoloured vanilla one), drawn at 32x32 for the detail, and its 3D
#    model (models/item/skin_*.json: every pixel a little box as thick as its part: a chunky pommel and guard, a round
#    grip, the blade bevelled from a raised middle to thin edges; the bows' limbs thick, the string thin):
#    textures/item/skin_<skin>_sword.png, skin_<skin>_bow.png and skin_<skin>_bow_pulling_0..2.png
#      Firebird     a leaf-shaped blade of fire, white-hot down its core to red edges, flames licking off its back edge;
#                   a guard of spread phoenix wings (gold, orange, red-tipped feathers); a red-wrapped grip; a ruby
#                   pommel. Its bow: limbs of fiery feathers, a burning string, a flame-tipped arrow.
#      Desert Camo  a tactical tanto knife-sword: a clipped tip, a serrated spine, sand/olive/brown camo, a bright
#                   bevel on the edge; a short olive guard, a paracord grip. Its bow: a camo compound bow with cams.
#      Gold Leaf    a slim black-obsidian blade with a gold filigree vine down its middle and gold edges; an ornate
#                   gold guard ending in curls; black grip with gold rings; a gold pommel with a violet gem.
#      Crimson Fang a jagged blood-red cleaver with bone teeth along both edges and dripping streaks; bone claw guard;
#                   a vertebrae grip; a little skull pommel. Its bow: bone limbs with spikes, red sinew string.
#      Purge Night  a black blade with neon-red edges and white hazard stripes, a chisel tip; a white diamond guard;
#                   a neon-striped grip. Its bow: black limbs with neon edges, a neon string.
#      Abyssal      a wavy (kris) blade of deep-sea navy with glowing cyan veins; coral guard; a pearl pommel. Its
#                   bow: teal limbs with glowing veins and coral spikes, a cyan string.
#  - the Skin Kit's icons: a spray can in each skin's colours (skin_kit_<skin>.png, 16x16)
#  - Phoenix Wings: its icon (phoenix_wings.png) and the texture on the player (textures/entity/phoenix_wings.png,
#    64x32: gold along the top (the leading edges), orange through the coverts, red to dark red at the feather tips)
# Run: powershell -File tools\make_weapon_skins.ps1
Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
Add-Type -ReferencedAssemblies System.Drawing, System.IO.Compression, System.IO.Compression.FileSystem -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Imaging;

public static class SkinTex
{
    static int N = 32;
    static int Cl(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int)v; }
    static double[] RGB(double r, double g, double b) { return new[] { r, g, b }; }
    static double[] Mix(double[] a, double[] b, double t) { t = Math.Max(0, Math.Min(1, t)); return new[] { a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t }; }
    static double[] Grad(double t, params double[][] stops)
    {
        t = Math.Max(0, Math.Min(1, t)) * (stops.Length - 1);
        int i = Math.Min(stops.Length - 2, (int)t);
        return Mix(stops[i], stops[i + 1], t - i);
    }
    static double[] Shade(double[] c, double k) { return new[] { c[0] * k, c[1] * k, c[2] * k }; }
    static double Hash(int x, int y, int seed) { uint h = (uint)(x * 374761393 + y * 668265263 + seed * 982451653); h = (h ^ (h >> 13)) * 1274126177; return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0; }
    static double Frac(double x) { return x - Math.Floor(x); }

    static readonly double[] WHITE = RGB(250, 248, 240), BONE = RGB(232, 222, 198), BONE_D = RGB(170, 158, 132);
    static readonly double[] GOLD = RGB(255, 212, 90), GOLD_D = RGB(186, 132, 34), ORANGE = RGB(244, 124, 28), RED = RGB(196, 42, 18), DARK = RGB(96, 14, 8);
    static readonly double[] NEON = RGB(255, 44, 80), BLACK = RGB(22, 20, 26), CYAN = RGB(90, 244, 250), NAVY = RGB(12, 40, 74), TEAL = RGB(24, 104, 128);

    // ── the sword: drawn along the diagonal from the pommel (bottom left) to the tip (top right). s: how far along
    // (pixels, 0 at the pommel's centre, about 35 at the tip), v: how far off the middle line (+ = lower right).
    // Each skin answers "what colour is here?" (null = nothing).
    delegate double[] Paint(double s, double v, int x, int y);

    static readonly double PX = 3.5, PY = 28.5;
    public const double TIP = 35.0;

    static Bitmap Draw(Paint paint, double[] outline)
    {
        Bitmap b = new Bitmap(N, N, PixelFormat.Format32bppArgb);
        bool[,] filled = new bool[N, N];
        double r2 = Math.Sqrt(0.5);
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            int hits = 0; double[] col = null;
            for (int k = 0; k < 4; k++)
            {
                double fx = x + 0.25 + 0.5 * (k % 2), fy = y + 0.25 + 0.5 * (k / 2);
                double dx = fx - PX, dy = fy - PY;
                double s = (dx - dy) * r2, v = (dx + dy) * r2;
                double[] c = paint(s, v, x, y);
                if (c != null) { hits++; if (col == null) col = c; }
            }
            {
                double dx = x + 0.5 - PX, dy = y + 0.5 - PY;
                double[] cc = paint((dx - dy) * r2, (dx + dy) * r2, x, y);
                if (cc != null) col = cc;
            }
            if (hits >= 2) { filled[x, y] = true; b.SetPixel(x, y, Color.FromArgb(255, Cl(col[0]), Cl(col[1]), Cl(col[2]))); }
        }
        // how thick each pixel is (the 3D model): a chunky pommel, a round grip, a thick guard, the blade bevelled from a
        // raised middle down to thin edges
        Depth = new double[N, N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            if (!filled[x, y]) continue;
            double dx = x + 0.5 - PX, dy = y + 0.5 - PY;
            double s = (dx - dy) * r2;
            if (s < 2.6) Depth[x, y] = 2.6;
            else if (s < 9.4) Depth[x, y] = 1.6;
            else if (s < 12.6) Depth[x, y] = 2.2;
            else { int e = EdgeDist(filled, x, y); Depth[x, y] = e <= 0 ? 0.6 : e == 1 ? 0.9 : 1.2; }
        }
        Outline(b, filled, outline);
        return b;
    }

    // how thick each pixel of the last drawing is (sixteenths of a block), 0 = empty
    public static double[,] Depth;

    // how many pixels to the nearest empty one (up to 3)
    static int EdgeDist(bool[,] filled, int x, int y)
    {
        for (int r = 1; r <= 3; r++)
            for (int j = -r; j <= r; j++) for (int i = -r; i <= r; i++)
            {
                int xx = x + i, yy = y + j;
                if (xx < 0 || yy < 0 || xx >= N || yy >= N || !filled[xx, yy]) return r - 1;
            }
        return 3;
    }

    // The 3D item model: every row of pixels becomes boxes (one per run of the same thickness), centred front to back,
    // the front and back showing the texture, the sides each pixel's edge. Pixels are half a model unit (32x32 on 16).
    // a knife's hold: like a sword's (item/handheld) but smaller in the hand
    public const string KNIFE_DISPLAY = "  \"display\": {\n" +
        "    \"thirdperson_righthand\": { \"rotation\": [0, -90, 55], \"translation\": [0, 3, 0.5], \"scale\": [0.6, 0.6, 0.6] },\n" +
        "    \"thirdperson_lefthand\": { \"rotation\": [0, 90, -55], \"translation\": [0, 3, 0.5], \"scale\": [0.6, 0.6, 0.6] },\n" +
        "    \"firstperson_righthand\": { \"rotation\": [0, -90, 25], \"translation\": [1.13, 3.2, 1.13], \"scale\": [0.38, 0.38, 0.38] },\n" +
        "    \"firstperson_lefthand\": { \"rotation\": [0, 90, -25], \"translation\": [1.13, 3.2, 1.13], \"scale\": [0.38, 0.38, 0.38] }\n" +
        "  },\n";

    public static void WriteModel(string path, string texture, string parent, Bitmap b) { WriteModel(path, texture, parent, b, ""); }

    public static void WriteModel(string path, string texture, string parent, Bitmap b, string display)
    {
        var sb = new System.Text.StringBuilder();
        var ci = System.Globalization.CultureInfo.InvariantCulture;
        Func<double, string> f = d => d.ToString("0.###", ci);
        sb.Append("{\n  \"parent\": \"" + parent + "\",\n  \"textures\": { \"layer0\": \"" + texture + "\", \"particle\": \"" + texture + "\" },\n" + display + "  \"elements\": [\n");
        bool first = true;
        for (int y = 0; y < N; y++)
        {
            int x = 0;
            while (x < N)
            {
                double d = Depth[x, y];
                if (d <= 0) { x++; continue; }
                int x1 = x;
                while (x1 + 1 < N && Math.Abs(Depth[x1 + 1, y] - d) < 0.01) x1++;
                double k = 16.0 / N;     // a pixel, in model units (half a unit at 32x32, a quarter at 64x64)
                double fx0 = x * k, fx1 = (x1 + 1) * k, fy0 = 16 - (y + 1) * k, fy1 = 16 - y * k;
                double z0 = 8 - d / 2, z1 = 8 + d / 2;
                string uvRow = f(x * k) + ", " + f(y * k) + ", " + f((x1 + 1) * k) + ", " + f((y + 1) * k);
                string uvBack = f((x1 + 1) * k) + ", " + f(y * k) + ", " + f(x * k) + ", " + f((y + 1) * k);
                string uvTop = f(x * k) + ", " + f(y * k) + ", " + f((x1 + 1) * k) + ", " + f(y * k + k);
                string uvW = f(x * k) + ", " + f(y * k) + ", " + f(x * k + k) + ", " + f((y + 1) * k);
                string uvE = f((x1 + 1) * k - k) + ", " + f(y * k) + ", " + f((x1 + 1) * k) + ", " + f((y + 1) * k);
                if (!first) sb.Append(",\n");
                first = false;
                sb.Append("    { \"from\": [" + f(fx0) + ", " + f(fy0) + ", " + f(z0) + "], \"to\": [" + f(fx1) + ", " + f(fy1) + ", " + f(z1) + "], \"faces\": {");
                sb.Append(" \"south\": { \"uv\": [" + uvRow + "], \"texture\": \"#layer0\" },");
                sb.Append(" \"north\": { \"uv\": [" + uvBack + "], \"texture\": \"#layer0\" },");
                sb.Append(" \"up\": { \"uv\": [" + uvTop + "], \"texture\": \"#layer0\" },");
                sb.Append(" \"down\": { \"uv\": [" + uvTop + "], \"texture\": \"#layer0\" },");
                sb.Append(" \"west\": { \"uv\": [" + uvW + "], \"texture\": \"#layer0\" },");
                sb.Append(" \"east\": { \"uv\": [" + uvE + "], \"texture\": \"#layer0\" } } }");
                x = x1 + 1;
            }
        }
        sb.Append("\n  ]\n}\n");
        System.IO.File.WriteAllText(path, sb.ToString());
    }

    static void Outline(Bitmap b, bool[,] filled, double[] outline)
    {
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            if (filled[x, y]) continue;
            bool edge = (x > 0 && filled[x - 1, y]) || (x < N - 1 && filled[x + 1, y]) || (y > 0 && filled[x, y - 1]) || (y < N - 1 && filled[x, y + 1]);
            if (edge)
            {
                b.SetPixel(x, y, Color.FromArgb(255, Cl(outline[0]), Cl(outline[1]), Cl(outline[2])));
                // an outline pixel is as thick as the thickest thing beside it
                double dd = 0;
                if (x > 0 && filled[x - 1, y]) dd = Math.Max(dd, Depth[x - 1, y]);
                if (x < N - 1 && filled[x + 1, y]) dd = Math.Max(dd, Depth[x + 1, y]);
                if (y > 0 && filled[x, y - 1]) dd = Math.Max(dd, Depth[x, y - 1]);
                if (y < N - 1 && filled[x, y + 1]) dd = Math.Max(dd, Depth[x, y + 1]);
                Depth[x, y] = dd;
            }
        }
    }

    // light from the top left (the -v side), a bright ridge down the middle
    static double Lit(double v, double hw) { double t = hw <= 0 ? 0 : v / hw; return 1.08 - 0.28 * Math.Max(-1, Math.Min(1, t)); }

    static double[] Firebird(double s, double v, int x, int y)
    {
        double a = Math.Abs(v);
        // pommel: a ruby
        double pd = Math.Sqrt(s * s + v * v);
        if (pd < 2.3) return pd < 0.9 && v < 0 ? RGB(255, 170, 170) : Grad(pd / 2.3, RGB(240, 40, 60), RGB(150, 10, 30));
        // grip: red wrap
        if (s >= 2 && s < 9.5 && a < 1.35) return Frac((s + v) * 0.55) < 0.5 ? RGB(150, 36, 20) : RGB(84, 16, 10);
        // guard: spread wings sweeping back toward the hilt, feathers gold to red at the tips
        if (a >= 1 && a < 9.5)
        {
            double back = (a - 1) * 0.45;
            if (s > 9.5 - back && s < 12.2 - back * 0.55)
            {
                int feather = (int)((a - 1) / 1.6);
                double[] c = Grad((a - 1) / 8.5, GOLD, ORANGE, RED);
                if (Frac((a - 1) / 1.6) < 0.22) c = Shade(c, 0.7);
                return feather % 2 == 0 ? c : Shade(c, 0.88);
            }
        }
        if (s >= 9.3 && s < 12.4 && a < 1.6) return GOLD_D;
        // blade: a leaf of fire, flames licking off its back (-v) edge
        if (s >= 12.2 && s <= TIP)
        {
            double u = (s - 12.2) / (TIP - 12.2);
            double hw = 2.4 + 1.4 * Math.Sin(Math.Min(1, u * 1.6) * Math.PI * 0.5) - (u > 0.55 ? (u - 0.55) / 0.45 * 3.8 : 0);
            hw = Math.Max(0, hw);
            double lick = (u > 0.08 && u < 0.85) ? 1.8 * Math.Pow(Math.Max(0, Math.Sin(s * 0.95)), 3) : 0;
            double lim = v < 0 ? hw + lick : hw;
            if (a <= lim)
            {
                if (v < 0 && a > hw) return Grad((a - hw) / Math.Max(0.1, lick), RED, DARK);
                double t = a / Math.Max(0.1, hw);
                double[] c = Grad(t, Mix(RGB(255, 246, 200), WHITE, u), RGB(255, 196, 60), ORANGE, RED);
                if (Math.Abs(v + 0.3) < 0.35 && u < 0.85) c = Mix(c, WHITE, 0.5);
                return Shade(c, Lit(v, hw) * 0.95 + 0.05);
            }
        }
        return null;
    }

    static double[] Camo(double s, double v, int x, int y)
    {
        double a = Math.Abs(v);
        if (s > -1.6 && s < 1.6 && a < 1.6) return (Math.Abs(s) < 0.5 && Math.Abs(v) < 0.5) ? RGB(20, 20, 18) : RGB(72, 74, 70);
        if (s >= 1.6 && s < 9.6 && a < 1.45) return Frac((s - v) * 0.5) < 0.5 ? RGB(96, 98, 56) : RGB(36, 38, 26);
        if (s >= 9.6 && s < 12.0 && a < 4.4) return a > 3.6 ? RGB(50, 54, 34) : RGB(84, 90, 52);
        if (s >= 12.0 && s <= TIP)
        {
            double hwEdge = 3.2, hwSpine = 2.1;
            if (s > 29.5) hwEdge = 3.2 * (TIP - s) / (TIP - 29.5);
            if (s > 31.5) hwSpine = 2.1 * (TIP - s) / (TIP - 31.5);
            if (s > 14 && s < 23 && Frac(s / 2.0) < 0.5) hwSpine -= 0.9;     // the serrated spine
            if (v < -hwSpine || v > hwEdge) return null;
            if (v > hwEdge - 0.9) return RGB(232, 224, 196);               // the bright bevel on the edge
            double h = Hash(x / 3, y / 3, 7);
            double[] c = h < 0.28 ? RGB(118, 112, 70) : h < 0.52 ? RGB(150, 108, 66) : h < 0.8 ? RGB(212, 188, 136) : RGB(232, 216, 170);
            return Shade(c, Lit(v, 2.6));
        }
        return null;
    }

    static double[] GoldLeaf(double s, double v, int x, int y)
    {
        double a = Math.Abs(v);
        // pommel: a gold teardrop with a violet gem
        double pd = Math.Sqrt((s - 0.5) * (s - 0.5) + v * v * 1.6);
        if (pd < 2.2) return pd < 0.9 ? RGB(170, 90, 240) : Shade(GOLD, Lit(v, 2) );
        if (s >= 2.2 && s < 9.8 && a < 1.2) return Frac(s / 1.9) < 0.3 ? GOLD : RGB(26, 22, 32);
        // guard: a gold bar ending in two curls
        if (s >= 9.8 && s < 11.6 && a < 5.0) return Shade(GOLD, a > 4 ? 0.8 : 1.0);
        double c1 = Math.Sqrt((s - 12.4) * (s - 12.4) + (a - 5.2) * (a - 5.2));
        if (c1 > 0.9 && c1 < 1.9 && !(s > 12.4 && a < 5.2)) return GOLD_D;
        if (s >= 11.6 && s <= TIP)
        {
            double u = (s - 11.6) / (TIP - 11.6);
            double hw = 2.0 * (1 - Math.Pow(u, 1.6)) + 0.2;
            if (a > hw) return null;
            if (a > hw - 0.55) return Shade(GOLD, 0.9);                     // gold edges
            double vine = 0.75 * Math.Sin(s * 0.75);
            if (Math.Abs(v - vine) < 0.42 && u < 0.9) return GOLD;           // the filigree vine
            if (Math.Abs(v + vine) < 0.3 && u < 0.8 && Frac(s / 3.0) < 0.4) return GOLD_D;   // its leaves
            return Shade(Grad(u, RGB(26, 20, 40), RGB(62, 50, 90), RGB(30, 24, 44)), Lit(v, hw));
        }
        return null;
    }

    static double[] Crimson(double s, double v, int x, int y)
    {
        double a = Math.Abs(v);
        // pommel: a little skull
        double pd = Math.Sqrt(s * s + v * v);
        if (pd < 2.5) return (Math.Abs(v) > 0.4 && Math.Abs(v) < 1.4 && s > -0.4 && s < 1.0) ? RGB(30, 6, 8) : Shade(BONE, Lit(v, 2.5));
        // grip: vertebrae
        if (s >= 2.5 && s < 9.6 && a < 1.3) return Frac(s / 1.6) < 0.62 ? BONE : RGB(120, 20, 24);
        // guard: two bone claws curling toward the tip
        foreach (int side in new[] { -1, 1 })
        {
            double cs = 8.2, cv = side * 5.4;
            double d = Math.Sqrt((s - cs) * (s - cs) + (v - cv) * (v - cv));
            if (d > 3.0 && d < 4.1 && s > 9.4 && side * v > 1.0) return Shade(BONE, d > 3.6 ? 0.8 : 1.0);
        }
        if (s >= 9.6 && s < 11.6 && a < 2.4) return BONE_D;
        if (s >= 11.6 && s <= TIP)
        {
            double u = (s - 11.6) / (TIP - 11.6);
            double hw = 2.9 + 0.8 * Math.Sin(u * Math.PI * 0.8) - (u > 0.7 ? (u - 0.7) / 0.3 * 3.7 : 0);
            hw = Math.Max(0, hw);
            double teeth = (u > 0.05 && u < 0.85) ? 1.3 * (1 - Frac((s + (v > 0 ? 1.5 : 0)) / 3.0)) : 0;
            if (a > hw + teeth) return null;
            if (a > hw) return Shade(BONE, 1.0 - (a - hw) * 0.15);       // the bone teeth
            if (Hash((int)(s * 0.7), v > 0 ? 1 : 0, 3) > 0.6 && Math.Abs(v - (v > 0 ? 1.2 : -1.2)) < 0.4) return RGB(228, 48, 58);   // drips
            return Shade(Grad(a / Math.Max(0.1, hw), RGB(176, 26, 38), RGB(120, 10, 22), RGB(70, 4, 12)), Lit(v, hw));
        }
        return null;
    }

    static double[] Purge(double s, double v, int x, int y)
    {
        double a = Math.Abs(v);
        double pd = Math.Sqrt(s * s + v * v);
        if (pd < 2.1) return pd < 1.1 ? NEON : WHITE;
        if (s >= 2 && s < 9.6 && a < 1.3) return Math.Abs(v) < 0.4 ? NEON : BLACK;
        // guard: a white diamond with a neon heart
        if (a + Math.Abs(s - 11.0) * 2.0 < 5.6) return a + Math.Abs(s - 11.0) * 2.0 < 2.0 ? NEON : WHITE;
        if (s >= 11.0 && s <= TIP)
        {
            double hw = 2.7;
            // a chisel tip: the edge side cut back
            double cut = TIP - s;
            if (v > 0 && v > cut * 1.1 - 0.5) return null;
            if (v < 0 && -v > cut * 0.4 + 0.2 && s > 31) return null;
            if (a > hw) return null;
            if (a > hw - 0.8) return Mix(NEON, WHITE, a > hw - 0.4 ? 0.0 : 0.3);
            if (Frac((s + v) / 4.2) < 0.3) return Shade(RGB(236, 236, 240), Lit(v, hw));
            return Shade(BLACK, Lit(v, hw) * 1.2);
        }
        return null;
    }

    static double[] Abyssal(double s, double v, int x, int y)
    {
        double a = Math.Abs(v);
        double pd = Math.Sqrt(s * s + v * v);
        if (pd < 2.2) return pd < 0.8 && v < 0 ? WHITE : Shade(RGB(226, 232, 236), Lit(v, 2.2));   // a pearl
        if (s >= 2 && s < 9.6 && a < 1.3) return Frac((s + v) * 0.6) < 0.5 ? TEAL : NAVY;
        // guard: coral, with little branches toward the tip
        if (s >= 9.6 && s < 11.5 && a < 5.0) return Shade(RGB(240, 118, 120), a > 4 ? 0.8 : 1);
        if (a > 3.6 && a < 4.8 && s >= 11.5 && s < 13.8) return RGB(240, 118, 120);
        if (a > 1.6 && a < 2.6 && s >= 11.5 && s < 12.7) return RGB(214, 90, 100);
        if (s >= 11.5 && s <= TIP)
        {
            double u = (s - 11.5) / (TIP - 11.5);
            double mid = 0.7 * Math.Sin(s * 0.6) * (1 - u * 0.5);            // the wave
            double hw = 2.3 * (1 - Math.Pow(u, 2.2)) + 0.25;
            double w = v - mid;
            if (Math.Abs(w) > hw) return null;
            double vein = 0.75 * Math.Sin(s * 1.25 + 1.0);
            if (Math.Abs(w - vein) < 0.38 && u < 0.92) return CYAN;          // a glowing vein
            if (Math.Abs(w) > hw - 0.5) return RGB(60, 160, 180);
            return Shade(Grad(Math.Abs(w) / hw, RGB(50, 170, 190), TEAL, RGB(20, 70, 104)), Lit(w, hw));
        }
        return null;
    }

    // Demolition (the Bomb Site's): a broad olive-drab blade with black stencil marks down it and a bright steel edge; a
    // plain steel guard; the grip wound in yellow-and-black hazard tape with a red wire spiralling over it; a red
    // detonator-cap pommel
    static readonly double[] OLIVE = RGB(98, 104, 60), HAZ_Y = RGB(240, 200, 30), WIRE = RGB(210, 36, 30);

    static double[] Demolition(double s, double v, int x, int y)
    {
        double a = Math.Abs(v);
        double pd = Math.Sqrt(s * s + v * v);
        if (pd < 2.2) return pd < 1.0 ? RGB(255, 120, 110) : WIRE;                       // the detonator cap
        if (s >= 2.0 && s < 9.6 && a < 1.5)
        {
            if (Math.Abs(Frac((s * 0.7 + v * 0.5)) - 0.5) < 0.12) return WIRE;              // the red wire
            return Frac((s + v) / 2.2) < 0.5 ? HAZ_Y : BLACK;                               // hazard tape
        }
        if (s >= 9.6 && s < 11.8 && a < 4.2) return Shade(STEEL, a > 3.4 ? 0.75 : 1.0);
        if (s >= 11.8 && s <= TIP)
        {
            double u = (s - 11.8) / (TIP - 11.8);
            double hw = 3.0 - (u > 0.7 ? (u - 0.7) / 0.3 * 2.9 : 0);
            if (a > hw) return null;
            if (v > hw - 0.8) return Shade(STEEL_L, 1.0);                                    // the edge
            if (Math.Abs(v + 0.4) < 0.45 && u > 0.1 && u < 0.75 && Frac(s / 2.6) < 0.55) return RGB(26, 28, 20);   // stencil marks
            return Shade(OLIVE, Lit(v, hw));
        }
        return null;
    }

    static double[] DemolitionLimb(double a, double d, double w, int x, int y)
    {
        if (Math.Abs(d) > w) return null;
        bool tape = Math.Abs(a - 0.5) < 0.08 || a < 0.07 || a > 0.93;
        if (tape) return Frac(a * 40 + d) < 0.5 ? HAZ_Y : BLACK;
        return Shade(OLIVE, 1.0 - (d + w) / (2 * w) * 0.25);
    }

    // ── the bow: a quarter circle along the top and left (like the vanilla bow), the string across the chord, pulled
    // toward the lower right; an arrow nocked when drawing. a: along the limb (0 the bottom tip .. 1 the top tip), d:
    // how far out from the limb's centre line (+ = outside, away from the string).
    delegate double[] LimbPaint(double a, double d, double w, int x, int y);

    const double CX = 27.5, CY = 27.5, R = 22.5, A0 = 172, A1 = 278;

    static double[] Pt(double a) { double t = (A0 + (A1 - A0) * a) * Math.PI / 180; return new[] { CX + R * Math.Cos(t), CY + R * Math.Sin(t) }; }

    static double SegDist(double px, double py, double[] p, double[] q)
    {
        double vx = q[0] - p[0], vy = q[1] - p[1];
        double t = Math.Max(0, Math.Min(1, ((px - p[0]) * vx + (py - p[1]) * vy) / (vx * vx + vy * vy)));
        double ex = p[0] + vx * t - px, ey = p[1] + vy * t - py;
        return Math.Sqrt(ex * ex + ey * ey);
    }

    static Bitmap Bow(LimbPaint limb, double[] stringCol, double[] head, double[] fletch, double[] outline, double pull)
    {
        Bitmap b = new Bitmap(N, N, PixelFormat.Format32bppArgb);
        bool[,] filled = new bool[N, N];
        Depth = new double[N, N];
        double[] tipA = Pt(0), tipB = Pt(1), grip = Pt(0.5);
        double mx = (tipA[0] + tipB[0]) / 2, my = (tipA[1] + tipB[1]) / 2;
        double ux = CX - mx, uy = CY - my, ul = Math.Sqrt(ux * ux + uy * uy); ux /= ul; uy /= ul;
        double[] nock = { mx + ux * 7.5 * pull, my + uy * 7.5 * pull };
        // the arrow: from the nock out past the grip
        double ax = grip[0] - nock[0], ay = grip[1] - nock[1], al = Math.Sqrt(ax * ax + ay * ay); ax /= al; ay /= al;
        double[] arrowEnd = { nock[0] + ax * (al + 8.0), nock[1] + ay * (al + 8.0) };
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            double px = x + 0.5, py = y + 0.5;
            double[] col = null;
            double dx = px - CX, dy = py - CY;
            double r = Math.Sqrt(dx * dx + dy * dy);
            double ang = Math.Atan2(dy, dx) * 180 / Math.PI; if (ang < 0) ang += 360;
            double a = (ang - A0) / (A1 - A0);
            if (a >= -0.02 && a <= 1.02)
            {
                double w = 0.95 + 1.15 * (1 - Math.Abs(2 * a - 1));
                col = limb(Math.Max(0, Math.Min(1, a)), R - r, w, x, y);
                if (col != null) Depth[x, y] = Math.Abs(R - r) > w ? 1.0 : (a < 0.06 || a > 0.94) ? 2.0 : Math.Abs(a - 0.5) < 0.07 ? 2.2 : 1.4;
            }
            if (pull > 0 && col == null)
            {
                // the arrow: fletching near the nock, the shaft, the head beyond the grip
                double along = (px - nock[0]) * ax + (py - nock[1]) * ay;
                double off = Math.Abs(-(px - nock[0]) * ay + (py - nock[1]) * ax);
                double len = al + 8.0;
                if (along >= 0 && along <= len)
                {
                    if (along > len - 3.5 && off < (len - along) * 0.55 + 0.3) col = head;
                    else if (along < 3.2 && off < 1.4) col = Frac(along) < 0.5 ? fletch : Shade(fletch, 0.8);
                    else if (off < 0.5) col = RGB(110, 80, 50);
                }
            }
            if (col != null && Depth[x, y] == 0) Depth[x, y] = 0.8;     // the arrow
            if (col != null) { filled[x, y] = true; b.SetPixel(x, y, Color.FromArgb(255, Cl(col[0]), Cl(col[1]), Cl(col[2]))); }
        }
        Outline(b, filled, outline);
        // the string, over everything
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            double px = x + 0.5, py = y + 0.5;
            double d = Math.Min(SegDist(px, py, tipA, nock), SegDist(px, py, nock, tipB));
            if (d < 0.5 && !filled[x, y]) { b.SetPixel(x, y, Color.FromArgb(255, Cl(stringCol[0]), Cl(stringCol[1]), Cl(stringCol[2]))); if (Depth[x, y] <= 0) Depth[x, y] = 0.4; }
        }
        return b;
    }

    static double[] FireLimb(double a, double d, double w, int x, int y)
    {
        // fiery feathers sticking out of the back of the limb
        double feather = Frac(a * 9);
        double len = (a > 0.08 && a < 0.92) ? 3.8 * Math.Sin(feather * Math.PI) * (1 - Math.Abs(2 * a - 1) * 0.5) : 0;
        if (d > w && d < w + len) return Grad((d - w) / Math.Max(0.1, len), ORANGE, RED, DARK);
        if (Math.Abs(d) > w) return null;
        if (Math.Abs(a - 0.5) < 0.06) return RGB(70, 16, 10);                  // the grip
        if (a < 0.05 || a > 0.95) return GOLD;                                  // gold tips
        return Grad((d + w) / (2 * w), RGB(255, 220, 110), ORANGE, RED);
    }

    static double[] CamoLimb(double a, double d, double w, int x, int y)
    {
        if ((a < 0.06 || a > 0.94) && Math.Abs(d) < 2.0) return Math.Abs(d) < 0.8 ? RGB(40, 40, 36) : RGB(120, 122, 116);   // cams
        if (Math.Abs(d) > w) return null;
        if (Math.Abs(a - 0.5) < 0.07) return RGB(40, 42, 28);
        double h = Hash(x / 3, y / 3, 11);
        return h < 0.3 ? RGB(118, 112, 70) : h < 0.55 ? RGB(150, 108, 66) : RGB(212, 188, 136);
    }

    static double[] GoldLimb(double a, double d, double w, int x, int y)
    {
        double curl = (a < 0.06 || a > 0.94) ? 0.8 : 0;
        if (Math.Abs(d) > w + curl) return null;
        if (Math.Abs(d) > w - 0.5 || curl > 0) return GOLD;
        if (Math.Abs(a - 0.5) < 0.06) return GOLD_D;
        return Frac(a * 7) < 0.15 ? GOLD_D : RGB(34, 26, 46);
    }

    static double[] BoneLimb(double a, double d, double w, int x, int y)
    {
        double spike = (a > 0.1 && a < 0.9) ? 2.2 * Math.Max(0, 1 - Frac(a * 6) * 2.2) : 0;
        if (d > w && d < w + spike) return BONE;
        if (Math.Abs(d) > w) return null;
        if (Math.Abs(a - 0.5) < 0.07) return RGB(120, 20, 24);
        return Frac(a * 10) < 0.18 ? RGB(150, 24, 30) : Shade(BONE, 1 - (d + w) / (2 * w) * 0.25);
    }

    static double[] PurgeLimb(double a, double d, double w, int x, int y)
    {
        if (Math.Abs(d) > w) return null;
        if (Math.Abs(a - 0.5) < 0.06) return WHITE;
        if (Math.Abs(d) > w - 0.55) return NEON;
        return Frac(a * 8) < 0.2 ? RGB(236, 236, 240) : BLACK;
    }

    static double[] AbyssLimb(double a, double d, double w, int x, int y)
    {
        double spike = (a > 0.12 && a < 0.88 && Frac(a * 5) < 0.18) ? 2.0 : 0;
        if (d > w && d < w + spike) return RGB(240, 118, 120);
        if (Math.Abs(d) > w) return null;
        if (Math.Abs(a - 0.5) < 0.06) return RGB(226, 232, 236);
        if (Math.Abs(d - 0.5 * Math.Sin(a * 30)) < 0.4) return CYAN;
        return Grad((d + w) / (2 * w), RGB(40, 150, 170), TEAL, NAVY);
    }

    public static void Make(string items, string skin)
    {
        Paint sword; LimbPaint limb; double[] str, head, fletch, outline;
        switch (skin)
        {
            case "firebird": sword = Firebird; limb = FireLimb; str = RGB(255, 214, 90); head = RGB(255, 150, 30); fletch = RED; outline = RGB(60, 10, 6); break;
            case "desert_camo": sword = Camo; limb = CamoLimb; str = RGB(200, 186, 150); head = RGB(90, 92, 88); fletch = RGB(118, 112, 70); outline = RGB(36, 32, 22); break;
            case "gold_leaf": sword = GoldLeaf; limb = GoldLimb; str = GOLD; head = GOLD; fletch = RGB(170, 90, 240); outline = RGB(16, 12, 20); break;
            case "crimson": sword = Crimson; limb = BoneLimb; str = RGB(170, 30, 40); head = BONE; fletch = RGB(150, 20, 30); outline = RGB(40, 4, 8); break;
            case "purge_night": sword = Purge; limb = PurgeLimb; str = NEON; head = WHITE; fletch = NEON; outline = RGB(10, 8, 12); break;
            case "demolition": sword = Demolition; limb = DemolitionLimb; str = RGB(30, 30, 30); head = RGB(90, 92, 88); fletch = HAZ_Y; outline = RGB(24, 26, 16); break;
            default: sword = Abyssal; limb = AbyssLimb; str = CYAN; head = RGB(226, 232, 236); fletch = TEAL; outline = RGB(6, 18, 34); break;
        }
        string models = System.IO.Path.GetFullPath(items + "/../../models/item");
        string tex = "capitalism:item/skin_" + skin;
        using (Bitmap b = Draw(sword, outline)) { b.Save(items + "/skin_" + skin + "_sword.png", ImageFormat.Png); WriteModel(models + "/skin_" + skin + "_sword.json", tex + "_sword", "minecraft:item/handheld", b); }
        using (Bitmap b = Bow(limb, str, head, fletch, outline, 0)) { b.Save(items + "/skin_" + skin + "_bow.png", ImageFormat.Png); WriteModel(models + "/skin_" + skin + "_bow.json", tex + "_bow", "minecraft:item/bow", b); }
        double[] pulls = { 0.35, 0.65, 1.0 };
        for (int i = 0; i < 3; i++) using (Bitmap b = Bow(limb, str, head, fletch, outline, pulls[i]))
        {
            b.Save(items + "/skin_" + skin + "_bow_pulling_" + i + ".png", ImageFormat.Png);
            WriteModel(models + "/skin_" + skin + "_bow_pulling_" + i + ".json", tex + "_bow_pulling_" + i, "minecraft:item/bow", b);
        }
    }

    // ── Grandpa Phoenix's knives (cases/Knives): drawn like the skins (32x32, a 3D model of little boxes) ──
    // the painter says the colour here and how thick (null = nothing)
    public delegate double[] KPaint(double s, double v, out double depth);

    static Bitmap DrawKnife(KPaint paint, double[] outline)
    {
        Bitmap b = new Bitmap(N, N, PixelFormat.Format32bppArgb);
        bool[,] filled = new bool[N, N];
        Depth = new double[N, N];
        double r2 = Math.Sqrt(0.5);
        double sc = 32.0 / N;     // the painters work in 32x32 pixels; finer grids sample them finer
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            int hits = 0; double dd;
            for (int k = 0; k < 4; k++)
            {
                double fx = (x + 0.25 + 0.5 * (k % 2)) * sc - PX, fy = (y + 0.25 + 0.5 * (k / 2)) * sc - PY;
                if (paint((fx - fy) * r2, (fx + fy) * r2, out dd) != null) hits++;
            }
            double cx = (x + 0.5) * sc - PX, cy = (y + 0.5) * sc - PY;
            double[] col = paint((cx - cy) * r2, (cx + cy) * r2, out dd);
            // thickness in quarter-units (fewer, bigger boxes in the model)
            if (hits >= 2 && col != null) { filled[x, y] = true; Depth[x, y] = Math.Round(dd * 4) / 4; b.SetPixel(x, y, Color.FromArgb(255, Cl(col[0]), Cl(col[1]), Cl(col[2]))); }
        }
        Outline(b, filled, outline);
        return b;
    }

    static readonly double[] STEEL = RGB(176, 182, 190), STEEL_L = RGB(226, 232, 238), STEEL_D = RGB(112, 118, 128), G10 = RGB(30, 30, 34);
    static readonly double[] PHX = RGB(240, 110, 30);

    // ── the Karambit, like the real thing: a claw blade sweeping round a true arc, its edge on the INSIDE of the curve,
    // a ground bevel down to a polished edge, notched grips on the spine near the guard, a little steel guard; a curved
    // black G10 grip with finger grooves underneath, steel liners showing along its edges, two screws; a neck and a
    // rounded steel finger ring at the end. Thickness: the ring and grip stand proud, the blade thins to its edge. ──
    static double[] Karambit(double s, double v, out double depth)
    {
        depth = 0;
        // the finger ring
        double rs = s - 2.2, rv = v + 0.25;
        double rd = Math.Sqrt(rs * rs + rv * rv);
        if (rd < 3.0 && rd > 1.75)
        {
            double lt = Lit(rv, 3.0) * (1 + 0.06 * Math.Sin(Math.Atan2(rv, rs) * 3));
            depth = rd > 2.75 || rd < 1.95 ? 1.0 : 1.5;                                   // rounded edges
            if (rd > 2.72) return Shade(STEEL_D, lt);
            if (rd < 1.98) return Shade(STEEL_L, lt);
            return Shade(Grad((rd - 1.75) / 1.25, STEEL_L, STEEL, STEEL_D), lt);
        }
        // the neck from the ring to the grip
        if (s >= 4.55 && s < 5.6 && Math.Abs(v + 0.05) < 1.15) { depth = 1.25; return Shade(STEEL, Lit(v, 1.15)); }
        // the grip: curved (its back humped), finger grooves underneath
        if (s >= 5.4 && s < 12.8)
        {
            double hu = (s - 5.4) / 7.4;
            double c = -0.55 * Math.Sin(hu * Math.PI) + 0.5 * hu;
            double top = c - 1.55;
            double bottom = c + 1.8 - 0.5 * Math.Pow(Math.Abs(Math.Sin(hu * Math.PI * 2.5)), 1.5);
            if (v >= top && v <= bottom)
            {
                depth = 1.75;
                double w = (v - top) / (bottom - top);
                if (w < 0.1 || w > 0.9) { depth = 1.5; return Shade(STEEL_D, Lit(v - c, 1.7)); }       // the liners
                foreach (double sx in new[] { 6.7, 11.3 })                                              // the screws
                {
                    double sd = Math.Sqrt((s - sx) * (s - sx) + (v - c - 0.1) * (v - c - 0.1));
                    if (sd < 0.55) { depth = 2.0; return sd < 0.22 ? RGB(40, 42, 46) : Shade(STEEL_L, Lit(v - c, 1.0)); }
                }
                double weave = Frac((s + v) * 1.4) < 0.5 ? 1.0 : 0.8;                                  // G10's texture
                return Shade(G10, Lit(v - c, 1.7) * 1.3 * weave);
            }
        }
        // the guard: a little steel hump where the blade starts
        if (s >= 12.4 && s < 13.4 && v > -2.0 && v < 2.7)
        {
            depth = 1.5;
            return Shade(Grad((v + 2.0) / 4.7, STEEL_L, STEEL, STEEL_D), s < 12.6 || s > 13.2 ? 0.85 : 1.0);
        }
        // the blade: round a circle whose middle is on the edge side; spine outside the curve, edge inside it
        const double Rb = 12.5, s0 = 13.3, v0 = 0.5, MAX = 1.38;
        double dx = s - s0, dy = (v0 + Rb) - v;
        double theta = Math.Atan2(dx, dy);
        if (theta < 0 || theta > MAX) return null;
        double u = theta / MAX;
        double wr = Math.Sqrt(dx * dx + dy * dy) - Rb;                  // + toward the spine, - toward the edge
        double spineW = 1.6 * Math.Pow(1 - u, 0.85) + 0.05;
        double edgeW = 2.7 * (1 - Math.Pow(u, 1.2)) + 0.05;
        if (wr > spineW || wr < -edgeW) return null;
        if (u < 0.22 && wr > spineW - 0.45 && Frac(theta * Rb * 1.6) < 0.45) return null;            // the jimping
        double t = (wr + edgeW) / (edgeW + spineW);                       // 0 edge .. 1 spine
        double brush = 1 + 0.04 * Math.Sin((theta * Rb + wr) * 9);       // satin brushing along the blade
        if (t < 0.1) { depth = 0.25; return Shade(RGB(240, 244, 248), brush); }                       // the edge
        if (t < 0.42) { depth = 0.25 + (t - 0.1) / 0.32 * 0.5; return Shade(Grad((t - 0.1) / 0.32, RGB(232, 236, 242), RGB(196, 202, 210)), brush); }   // the bevel
        if (u > 0.68 && t > 0.72) { depth = 0.5; return Shade(RGB(214, 220, 228), brush); }         // the swedge at the tip
        depth = 0.75;
        if (t > 0.93) return Shade(STEEL_D, brush);                                                    // the spine
        return Shade(Grad((t - 0.42) / 0.58, RGB(178, 184, 192), RGB(150, 156, 166)), brush * Lit(-wr, 2.0));
    }

    // ── the Butterfly Knife with its handles at these angles (degrees: 0 = closed together into the grip, the knife
    // open; 180 = swung round over the blade, shut). Handle A swings out on one side, B on the other. Like the real thing:
    // a satin clip-point blade with a hollow grind and a bright edge, a kick and a choil at its root; CHANNEL handles
    // (a bright chamfered rim, a darker channel, a row of round holes you can see the blade through), rounded ends, torx
    // pins at the pivots, a black T-latch on A's end. ──
    static KPaint Butterfly(double angA, double angB)
    {
        return (double s, double v, out double depth) =>
        {
            depth = 0;
            const double ps = 14.0, pin = 1.2, hw = 1.25;
            // the pins
            foreach (double pv in new[] { -pin, pin })
            {
                double pd = Math.Sqrt((s - ps) * (s - ps) + (v - pv) * (v - pv));
                if (pd < 0.75) { depth = 2.0; return pd < 0.3 ? RGB(36, 38, 42) : Shade(STEEL_L, Lit(v - pv, 0.75)); }
            }
            // the handles (over the blade)
            for (int h = 0; h < 2; h++)
            {
                double ang = (h == 0 ? angA : angB) * Math.PI / 180.0;
                double pv = h == 0 ? -pin : pin;
                double dirS = -Math.Cos(ang), dirV = (h == 0 ? -1 : 1) * Math.Sin(ang);
                double qs = s - ps, qv = v - pv;
                double along = qs * dirS + qv * dirV, across = -qs * dirV + qv * dirS;
                // A's latch: a black T across its end
                if (h == 0 && along > 11.7 && along < 12.5 && Math.Abs(across) < hw + 0.7) { depth = 1.75; return Shade(G10, 1.2); }
                if (along < -0.9 || along > 12.6) continue;
                // rounded ends
                double endD = along > 11.35 ? along - 11.35 : along < 0.35 ? 0.35 - along : 0;
                if (Math.Sqrt(endD * endD + across * across) > hw) continue;
                // the holes (the blade shows through)
                bool hole = false;
                for (int k = 0; k < 6; k++)
                {
                    double hs = 2.2 + 1.6 * k;
                    if (Math.Sqrt((along - hs) * (along - hs) + across * across) < 0.5) hole = true;
                }
                if (hole) continue;
                if (Math.Abs(across) > hw - 0.35) { depth = 1.5; return Shade(STEEL_L, across > 0 ? 0.88 : 1.1); }   // the chamfered rim
                depth = 1.25;
                return Shade(Grad((across + hw) / (2 * hw), RGB(150, 156, 164), RGB(110, 116, 126)), 1.0);         // the channel
            }
            // the blade, from the pivots out to its point
            if (s >= 13.0 && s <= 30.5)
            {
                double u = (s - 13.0) / 17.5;
                double spine = u < 0.6 ? -1.65 : -1.65 + 1.85 * Math.Pow((u - 0.6) / 0.4, 0.8);             // the clip
                double edge = u < 0.7 ? 1.75 : 1.75 - 1.55 * Math.Pow((u - 0.7) / 0.3, 1.6);                 // the belly
                if (s >= 13.0 && s < 14.9) { spine = -1.8; edge = 1.95; }                                     // the tang
                if (s >= 14.9 && s < 15.7) edge = 1.3 + 0.45 * Math.Abs(s - 15.3) / 0.4;                      // the choil
                if (v < spine || v > edge) return null;
                double t = (v - spine) / (edge - spine);                                                       // 0 spine .. 1 edge
                double brush = 1 + 0.035 * Math.Sin((s + v * 0.2) * 7);
                if (s < 14.9) { depth = 1.0; return Shade(STEEL, brush * 0.95); }
                if (t > 0.9) { depth = 0.25; return Shade(RGB(240, 244, 248), brush); }                       // the edge
                if (t > 0.55) { depth = 0.25 + (0.9 - t) / 0.35 * 0.5; return Shade(Grad((t - 0.55) / 0.35, RGB(160, 166, 176), RGB(226, 230, 238)), brush); }   // the hollow grind
                if (u > 0.6 && t < 0.28) { depth = 0.5; return Shade(RGB(212, 218, 226), brush); }             // the swedge on the clip
                depth = 0.75;
                if (t < 0.06) return Shade(STEEL_D, brush);                                                    // the spine
                return Shade(RGB(180, 186, 194), brush * Lit(v, 1.8));
            }
            return null;
        };
    }

    static double Ease(double v) { v = Math.Max(0, Math.Min(1, v)); return v * v * (3 - 2 * v); }

    // The flip, as the inspect goes (p 0..1, the same timeline as client/KnifeInspect): (handle A, handle B) in degrees.
    // B swings shut (0.02-0.12), then A (0.12-0.22); shut while it's twirled (to 0.55); B swings back open (0.55-0.64),
    // then A (0.64-0.73); open after.
    public static double[] Flip(double p)
    {
        double b = p < 0.55 ? 180 * Ease((p - 0.02) / 0.10) : 180 * (1 - Ease((p - 0.55) / 0.09));
        double a = p < 0.64 ? 180 * Ease((p - 0.12) / 0.10) : 180 * (1 - Ease((p - 0.64) / 0.09));
        return new[] { a, b };
    }

    public static void MakeKnives(string items) { int was = N; N = 64; try { MakeKnives64(items); } finally { N = was; } }

    // (at 64x64: four times the detail of the skins)
    static void MakeKnives64(string items)
    {
        string models = System.IO.Path.GetFullPath(items + "/../../models/item");
        string defs = System.IO.Path.GetFullPath(items + "/../../items");
        double[] outline = RGB(16, 16, 20);
        using (Bitmap b = DrawKnife(Karambit, outline)) { b.Save(items + "/karambit.png", ImageFormat.Png); WriteModel(models + "/karambit.json", "capitalism:item/karambit", "minecraft:item/handheld", b, KNIFE_DISPLAY); }
        // a frame for every few degrees the handles move, sampled along the inspect so they swing smoothly; the item
        // definition (items/butterfly_knife.json) picks the frame by the inspect's progress
        var frames = new System.Collections.Generic.List<string>();
        var entries = new System.Text.StringBuilder();
        var ci = System.Globalization.CultureInfo.InvariantCulture;
        string last = null;
        for (int i = 0; i <= 200; i++)
        {
            double p = i / 200.0;
            double[] f = Flip(p);
            string key = (Math.Round(f[0] / 6) * 6).ToString(ci) + "_" + (Math.Round(f[1] / 6) * 6).ToString(ci);
            int idx = frames.IndexOf(key);
            if (idx < 0)
            {
                idx = frames.Count;
                frames.Add(key);
                using (Bitmap b = DrawKnife(Butterfly(Math.Round(f[0] / 6) * 6, Math.Round(f[1] / 6) * 6), outline))
                {
                    b.Save(items + "/butterfly_knife_" + idx + ".png", ImageFormat.Png);
                    WriteModel(models + "/butterfly_knife_" + idx + ".json", "capitalism:item/butterfly_knife_" + idx, "minecraft:item/handheld", b, KNIFE_DISPLAY);
                }
            }
            if (key == last || i == 0) { last = key; continue; }
            last = key;
            if (entries.Length > 0) entries.Append(",\n");
            entries.Append("      { \"threshold\": " + p.ToString("0.###", ci) + ", \"model\": { \"type\": \"minecraft:model\", \"model\": \"capitalism:item/butterfly_knife_" + idx + "\" } }");
        }
        // in the inventory, on the ground and in frames: a flat 16x16 icon (drawn below, centred); in the hand: the 3D one
        System.IO.File.WriteAllText(defs + "/butterfly_knife.json", "{\n  \"model\": {\n    \"type\": \"minecraft:select\",\n    \"property\": \"minecraft:display_context\",\n"
            + "    \"cases\": [ { \"when\": [\"gui\", \"ground\", \"fixed\"], \"model\": { \"type\": \"minecraft:model\", \"model\": \"capitalism:item/butterfly_knife_icon\" } } ],\n"
            + "    \"fallback\": {\n    \"type\": \"minecraft:range_dispatch\",\n    \"property\": \"capitalism:knife_inspect\",\n    \"entries\": [\n"
            + entries + "\n    ],\n    \"fallback\": { \"type\": \"minecraft:model\", \"model\": \"capitalism:item/butterfly_knife_0\" }\n  }\n  }\n}\n");
        System.IO.File.WriteAllText(defs + "/karambit.json", "{\n  \"model\": {\n    \"type\": \"minecraft:select\",\n    \"property\": \"minecraft:display_context\",\n"
            + "    \"cases\": [ { \"when\": [\"gui\", \"ground\", \"fixed\"], \"model\": { \"type\": \"minecraft:model\", \"model\": \"capitalism:item/karambit_icon\" } } ],\n"
            + "    \"fallback\": { \"type\": \"minecraft:model\", \"model\": \"capitalism:item/karambit\" }\n  }\n}\n");
        foreach (string k in new[] { "karambit", "butterfly_knife" })
            System.IO.File.WriteAllText(models + "/" + k + "_icon.json", "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": { \"layer0\": \"capitalism:item/" + k + "_icon\" }\n}\n");
    }

    // ── skins on tools and armour: each skin's PATTERN painted over the real shape (read from the Minecraft jar, never
    // copied into the mod as it is), shaded by the original's light and dark; doubled to 32x32 for the detail ──
    static double[] Pattern(string skin, int x, int y, double lum, bool grip)
    {
        double h = Hash(x / 2, y / 2, 5), f = Hash(x, y, 9);
        double[] c;
        switch (skin)
        {
            case "firebird": c = grip ? RGB(70, 20, 12) : Grad(y / 31.0, RGB(255, 236, 150), ORANGE, RED, DARK); if (!grip && f > 0.93) c = RGB(255, 250, 210); break;
            case "desert_camo": c = grip ? RGB(70, 72, 44) : (h < 0.3 ? RGB(118, 112, 70) : h < 0.55 ? RGB(150, 108, 66) : h < 0.8 ? RGB(212, 188, 136) : RGB(232, 216, 170)); break;
            case "gold_leaf": c = grip ? GOLD_D : (lum > 0.72 || f > 0.86 ? GOLD : RGB(34, 26, 48)); break;
            case "crimson": c = grip ? BONE : (lum > 0.75 ? BONE : f > 0.9 ? RGB(228, 48, 58) : RGB(140, 16, 28)); break;
            case "purge_night": c = grip ? WHITE : (lum > 0.72 ? NEON : Frac((x + y) / 6.0) < 0.25 ? RGB(236, 236, 240) : BLACK); break;
            case "abyssal": c = grip ? TEAL : (Math.Abs(Math.Sin(x * 0.55 + y * 0.35)) < 0.18 ? CYAN : Grad(lum, NAVY, TEAL, RGB(50, 170, 190))); break;
            default: c = grip ? (Frac((x + y) / 4.0) < 0.5 ? HAZ_Y : BLACK) : (f > 0.9 ? RGB(26, 28, 20) : OLIVE); break;   // demolition
        }
        return Shade(c, 0.55 + lum * 0.7);
    }

    // each skin's trim colour (armour edges, rivets)
    public static double[] Accent(string skin)
    {
        switch (skin)
        {
            case "firebird": return GOLD;
            case "desert_camo": return RGB(60, 62, 38);
            case "gold_leaf": return GOLD;
            case "crimson": return BONE;
            case "purge_night": return NEON;
            case "abyssal": return CYAN;
            default: return HAZ_Y;
        }
    }

    // `armour`: a bright trim along every edge of the shape (a rim) and a rivet now and then just inside it
    static Bitmap Repaint(Bitmap src, string skin, int scale, bool tool, bool armour)
    {
        int w = src.Width * scale, h = src.Height * scale;
        Bitmap dst = new Bitmap(w, h, PixelFormat.Format32bppArgb);
        double[] accent = Accent(skin);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++)
        {
            int sx = x / scale, sy = y / scale;
            Color c = src.GetPixel(sx, sy);
            if (c.A == 0) { dst.SetPixel(x, y, Color.Transparent); continue; }
            double lum = (0.3 * c.R + 0.59 * c.G + 0.11 * c.B) / 255.0;
            bool outline = lum < 0.12;
            bool grip = tool && c.R >= c.B + 12;           // a tool's wooden handle
            double[] col = outline ? Shade(Pattern(skin, x, y, 0.3, grip), 0.35) : Pattern(skin, x, y, lum, grip);
            if (armour && !outline)
            {
                // how close to the edge of the shape (in the source's pixels)
                bool edge = false, near = false;
                for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++)
                {
                    int xx = sx + i, yy = sy + j;
                    bool empty = xx < 0 || yy < 0 || xx >= src.Width || yy >= src.Height || src.GetPixel(xx, yy).A == 0
                        || (0.3 * src.GetPixel(xx, yy).R + 0.59 * src.GetPixel(xx, yy).G + 0.11 * src.GetPixel(xx, yy).B) / 255.0 < 0.12;
                    if (empty) { if (i == 0 || j == 0) edge = true; else near = true; }
                }
                if (edge) col = Shade(accent, 0.75 + lum * 0.45);
                else if (near && (x + y) % (3 * scale) == 0) col = Shade(accent, 1.1);       // rivets
            }
            dst.SetPixel(x, y, Color.FromArgb(c.A, Cl(col[0]), Cl(col[1]), Cl(col[2])));
        }
        return dst;
    }

    // a 32x32 item in 3D: a raised rim round its edge, the middle a little lower, the very edge thin
    static void GearDepth(Bitmap b, bool armour)
    {
        bool[,] filled = new bool[N, N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++) filled[x, y] = b.GetPixel(x, y).A > 0;
        Depth = new double[N, N];
        for (int y = 0; y < N; y++) for (int x = 0; x < N; x++)
        {
            if (!filled[x, y]) continue;
            int e = EdgeDist(filled, x, y);
            Depth[x, y] = !armour ? (e == 0 ? 0.7 : 1.1) : (e == 0 ? 0.9 : e <= 2 ? 1.7 : 1.25);
        }
    }

    static Bitmap Load(System.IO.Compression.ZipArchive jar, string path)
    {
        var entry = jar.GetEntry(path);
        if (entry == null) return null;
        var ms = new System.IO.MemoryStream();
        using (var s = entry.Open()) s.CopyTo(ms);
        ms.Position = 0;
        return new Bitmap(ms);
    }

    static string Text(System.IO.Compression.ZipArchive jar, string path)
    {
        var entry = jar.GetEntry(path);
        if (entry == null) return null;
        using (var r = new System.IO.StreamReader(entry.Open())) return r.ReadToEnd();
    }

    // the value of "model" in a vanilla item definition (to keep as the fallback: tints, trims and all)
    static string ModelOf(string json)
    {
        int k = json.IndexOf("\"model\"");
        int i = json.IndexOf('{', k);
        int depth = 0;
        for (int j = i; j < json.Length; j++)
        {
            if (json[j] == '{') depth++;
            else if (json[j] == '}') { depth--; if (depth == 0) return json.Substring(i, j - i + 1); }
        }
        return null;
    }

    public static readonly string[] SKINS = { "firebird", "desert_camo", "gold_leaf", "crimson", "purge_night", "abyssal", "demolition" };

    public static void MakeGear(string assets, string jarPath)
    {
        string items = assets + "/capitalism/textures/item", models = assets + "/capitalism/models/item";
        using (var jar = System.IO.Compression.ZipFile.OpenRead(jarPath))
        {
            string[] types = { "pickaxe", "axe", "helmet", "chestplate", "leggings", "boots" };
            foreach (string skin in SKINS)
            {
                foreach (string type in types)
                {
                    bool tool = type == "pickaxe" || type == "axe";
                    using (Bitmap src = Load(jar, "assets/minecraft/textures/item/diamond_" + type + ".png"))
                    using (Bitmap b = Repaint(src, skin, 2, tool, !tool))
                    {
                        b.Save(items + "/skin_" + skin + "_" + type + ".png", ImageFormat.Png);
                        GearDepth(b, !tool);
                        WriteModel(models + "/skin_" + skin + "_" + type + ".json", "capitalism:item/skin_" + skin + "_" + type, tool ? "minecraft:item/handheld" : "minecraft:item/generated", b);
                    }
                }
                // worn: the armour on the body (both layers), and its equipment asset
                foreach (string layer in new[] { "humanoid", "humanoid_leggings" })
                {
                    string dir = assets + "/capitalism/textures/entity/equipment/" + layer;
                    System.IO.Directory.CreateDirectory(dir);
                    using (Bitmap src = Load(jar, "assets/minecraft/textures/entity/equipment/" + layer + "/diamond.png"))
                    using (Bitmap b = Repaint(src, skin, 2, false, true)) b.Save(dir + "/skin_" + skin + ".png", ImageFormat.Png);
                }
                // the extra 3D pieces on worn armour (client/SkinArmorLayer): the pattern in plates, trimmed and riveted
                {
                    string dir = assets + "/capitalism/textures/entity/skin_armor";
                    System.IO.Directory.CreateDirectory(dir);
                    double[] accent = Accent(skin);
                    using (Bitmap b = new Bitmap(64, 64, PixelFormat.Format32bppArgb))
                    {
                        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++)
                        {
                            bool trim = x % 8 == 0 || y % 8 == 0;
                            bool rivet = x % 8 == 2 && y % 8 == 2;
                            double lum = 0.62 + 0.18 * Math.Sin(x * 0.4) * Math.Cos(y * 0.3) - (x % 8 == 7 || y % 8 == 7 ? 0.15 : 0.0);
                            double[] col = trim ? Shade(accent, 0.85) : rivet ? Shade(accent, 1.15) : Pattern(skin, x, y, lum, false);
                            b.SetPixel(x, y, Color.FromArgb(255, Cl(col[0]), Cl(col[1]), Cl(col[2])));
                        }
                        b.Save(dir + "/" + skin + ".png", ImageFormat.Png);
                    }
                }
                System.IO.Directory.CreateDirectory(assets + "/capitalism/equipment");
                System.IO.File.WriteAllText(assets + "/capitalism/equipment/skin_" + skin + ".json",
                    "{\n  \"layers\": {\n    \"humanoid\": [ { \"texture\": \"capitalism:skin_" + skin + "\" } ],\n    \"humanoid_leggings\": [ { \"texture\": \"capitalism:skin_" + skin + "\" } ]\n  }\n}\n");
            }
            // every vanilla pickaxe, axe and armour piece picks its skin's model, or its own (the vanilla definition kept)
            string[] tools = { "wooden", "stone", "copper", "iron", "golden", "diamond", "netherite" };
            string[] armours = { "leather", "chainmail", "copper", "iron", "golden", "diamond", "netherite" };
            var ids = new System.Collections.Generic.List<string[]>();
            foreach (string m in tools) { ids.Add(new[] { m + "_pickaxe", "pickaxe" }); ids.Add(new[] { m + "_axe", "axe" }); }
            foreach (string m in armours) foreach (string t in new[] { "helmet", "chestplate", "leggings", "boots" }) ids.Add(new[] { m + "_" + t, t });
            System.IO.Directory.CreateDirectory(assets + "/minecraft/items");
            foreach (string[] id in ids)
            {
                string vanilla = Text(jar, "assets/minecraft/items/" + id[0] + ".json");
                if (vanilla == null) continue;
                string fallback = ModelOf(vanilla);
                var sb = new System.Text.StringBuilder();
                sb.Append("{\n  \"model\": {\n    \"type\": \"minecraft:select\",\n    \"property\": \"minecraft:custom_model_data\",\n    \"index\": 0,\n    \"cases\": [\n");
                for (int i = 0; i < SKINS.Length; i++)
                    sb.Append("      { \"when\": \"" + SKINS[i] + "\", \"model\": { \"type\": \"minecraft:model\", \"model\": \"capitalism:item/skin_" + SKINS[i] + "_" + id[1] + "\" } }" + (i < SKINS.Length - 1 ? ",\n" : "\n"));
                sb.Append("    ],\n    \"fallback\": " + fallback + "\n  }\n}\n");
                System.IO.File.WriteAllText(assets + "/minecraft/items/" + id[0] + ".json", sb.ToString());
            }
        }
    }

    // ── 16x16 icons ──
    static Bitmap img;
    static void P(int x, int y, double[] c) { if (x >= 0 && y >= 0 && x < img.Width && y < img.Height) img.SetPixel(x, y, Color.FromArgb(255, Cl(c[0]), Cl(c[1]), Cl(c[2]))); }

    // a spray can: the body in the skin's colours, a white cap, a label band
    public static void Kit(string path, double[] body, double[] dark, double[] band)
    {
        img = new Bitmap(16, 16, PixelFormat.Format32bppArgb);
        double[] cap = { 236, 236, 232 }, capDark = { 170, 170, 176 }, nozzle = { 60, 60, 64 }, outline = { 28, 24, 22 };
        for (int y = 5; y <= 14; y++) for (int x = 5; x <= 10; x++) P(x, y, x == 5 ? Mix(body, new double[] { 255, 255, 255 }, 0.25) : x >= 9 ? dark : body);
        for (int y = 8; y <= 10; y++) for (int x = 5; x <= 10; x++) P(x, y, x >= 9 ? Mix(band, new double[] { 0, 0, 0 }, 0.3) : band);
        for (int x = 6; x <= 9; x++) { P(x, 3, cap); P(x, 4, x >= 8 ? capDark : cap); }
        P(7, 2, nozzle); P(8, 2, nozzle);
        for (int y = 5; y <= 14; y++) { P(4, y, outline); P(11, y, outline); }
        for (int x = 5; x <= 10; x++) P(x, 15, outline);
        P(5, 4, outline); P(10, 4, outline); P(6, 6, Mix(body, new double[] { 255, 255, 255 }, 0.5));
        P(10, 1, band); P(11, 2, band); P(12, 1, Mix(band, new double[] { 255, 255, 255 }, 0.4)); P(12, 3, band); P(13, 2, Mix(band, new double[] { 255, 255, 255 }, 0.5));
        img.Save(path, ImageFormat.Png);
        img.Dispose();
    }

    // the wings on the player: 64x32, by height (the model's boxes take their colours from where their UVs sit)
    public static void WingsEntity(string path)
    {
        img = new Bitmap(64, 32, PixelFormat.Format32bppArgb);
        for (int y = 0; y < 32; y++) for (int x = 0; x < 64; x++)
        {
            double[] c = y < 4 ? Mix(GOLD, ORANGE, y / 6.0) : Grad((y - 4) / 27.0, ORANGE, RED, DARK);
            if (x % 3 == 0) c = Mix(c, new double[] { 0, 0, 0 }, 0.22);
            if (y >= 12 && (x % 8 == 3 || x % 8 == 4)) c = Mix(c, GOLD, 0.35);
            double n = (Hash(x, y, 3) - 0.5) * 18;
            P(x, y, new[] { c[0] + n, c[1] + n, c[2] + n });
        }
        img.Save(path, ImageFormat.Png);
        img.Dispose();
    }

    // its icon: two wings spread, gold at the top, red at the tips
    public static void WingsIcon(string path)
    {
        img = new Bitmap(16, 16, PixelFormat.Format32bppArgb);
        string[] rows = {
            "................",
            "................",
            "..gg........gg..",
            ".gooo......ooog.",
            ".goooo....oooog.",
            "gooooro..orooooog",
            "gooorrro.orrrooog",
            ".oorrrrrorrrrroo.",
            ".orrrrrrrrrrrrro.",
            "..rrrdrrrrrdrrr..",
            "..rrd.rrrr.drrr..",
            "...d..rddr..d....",
            "......d..d.......",
            "................",
            "................",
            "................" };
        for (int y = 0; y < 16; y++) for (int x = 0; x < 16 && x < rows[y].Length; x++)
        {
            char ch = rows[y][x];
            double[] c = ch == 'g' ? GOLD : ch == 'o' ? ORANGE : ch == 'r' ? RED : ch == 'd' ? DARK : null;
            if (c != null) P(x, y, c);
        }
        img.Save(path, ImageFormat.Png);
        img.Dispose();
    }
}
'@

$root = Join-Path $PSScriptRoot '..'
$items = (Resolve-Path (Join-Path $root 'src\main\resources\assets\capitalism\textures\item')).Path
$entity = (Resolve-Path (Join-Path $root 'src\main\resources\assets\capitalism\textures\entity')).Path
foreach ($skin in @('firebird', 'desert_camo', 'gold_leaf', 'crimson', 'purge_night', 'abyssal', 'demolition')) { [SkinTex]::Make($items, $skin) }
[SkinTex]::Kit("$items\skin_kit_firebird.png", [double[]](226, 64, 14), [double[]](140, 16, 8), [double[]](255, 214, 90))
[SkinTex]::Kit("$items\skin_kit_desert_camo.png", [double[]](196, 170, 120), [double[]](118, 112, 70), [double[]](146, 104, 64))
[SkinTex]::Kit("$items\skin_kit_gold_leaf.png", [double[]](40, 32, 52), [double[]](22, 18, 30), [double[]](246, 204, 84))
[SkinTex]::Kit("$items\skin_kit_crimson.png", [double[]](150, 20, 32), [double[]](90, 8, 16), [double[]](232, 222, 198))
[SkinTex]::Kit("$items\skin_kit_purge_night.png", [double[]](30, 28, 34), [double[]](14, 12, 18), [double[]](255, 44, 80))
[SkinTex]::Kit("$items\skin_kit_abyssal.png", [double[]](24, 104, 128), [double[]](12, 40, 74), [double[]](90, 244, 250))
[SkinTex]::Kit("$items\skin_kit_demolition.png", [double[]](98, 104, 60), [double[]](58, 62, 34), [double[]](240, 200, 30))
[SkinTex]::MakeKnives($items)
# skins on pickaxes, axes and armour (patterns over the real shapes, from the Minecraft jar in .gradle\caches)
$jar = Get-ChildItem -Path (Join-Path $root '.gradle\caches\minecraft\versions') -Recurse -Filter client.jar | Select-Object -First 1
if ($jar) { [SkinTex]::MakeGear((Resolve-Path (Join-Path $root 'src\main\resources\assets')).Path, $jar.FullName) } else { 'No Minecraft client.jar (run a gradle build first): skipped the tool and armour skins' }
[SkinTex]::WingsEntity("$entity\phoenix_wings.png")
[SkinTex]::WingsIcon("$items\phoenix_wings.png")

# the knives' inventory icons: plain 16x16 pixel art, centred (the 3D models are for the hand)
function KnifeIcon($name, $rows) {
  $pal = @{ 'o' = @(20, 20, 24); 'W' = @(238, 240, 244); 'L' = @(168, 174, 184); 'D' = @(112, 118, 128); 'k' = @(36, 36, 40); 'g' = @(70, 70, 76); 'S' = @(204, 208, 216); 'h' = @(58, 62, 70); 'P' = @(250, 250, 252) }
  $b = New-Object System.Drawing.Bitmap 16, 16
  for ($y = 0; $y -lt 16; $y++) { for ($x = 0; $x -lt 16; $x++) { $ch = [string]$rows[$y][$x]; if ($pal.ContainsKey($ch)) { $c = $pal[$ch]; $b.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $c[0], $c[1], $c[2])) } } }
  $b.Save("$items\$name.png", [System.Drawing.Imaging.ImageFormat]::Png); $b.Dispose()
}
KnifeIcon 'karambit_icon' @(
 '................',
 '.........oooo...',
 '.......ooLLLLoo.',
 '......oLLLLLLLLo',
 '.....oLLLWWWoLLo',
 '.....oLLWoooooLo',
 '....ogLWo....oLo',
 '...oggoo.....oWo',
 '...ogko.......o.',
 '..ogko..........',
 '..okko..........',
 '.oSSo...........',
 'oS..So..........',
 'oS..So..........',
 '.oSSo...........',
 '................')
KnifeIcon 'butterfly_knife_icon' @(
 '..............o.',
 '.............oWo',
 '............oWLo',
 '...........oWLDo',
 '..........oWLDo.',
 '.........oWLDo..',
 '........oWLDo...',
 '.......oWLDo....',
 '......oPoooo....',
 '.....oSSSo......',
 '....oShSo.......',
 '...oSSSo........',
 '..oShSo.........',
 '.oSSSo..........',
 'okkSo...........',
 '.oo.............')
'saved'
