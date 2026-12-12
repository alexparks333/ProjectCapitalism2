# Draws the Boss Chart's poster (textures/block/boss_chart.png) and its tick (boss_chart_tick.png), for
# client/BossChartRenderer (Town.md > The Boss Chart). The poster covers the billboard's face, 7 blocks wide and 4 tall,
# at 64 pixels a block: an aged parchment sheet on the dark board, a rule under the title (the game writes the title and
# the count), and nine frames (five on top, four under): a dark wooden frame lined in gold round a pale, spot-lit backdrop (so a boss's black
# silhouette stands out), a brass name plate under it with a tick box at its end. Positions must match the renderer's
# FRAME_W / FRAME_GAP / PIC_H / ROW_PIC_BOTTOM / PLATE_DROP / PLATE_H / BOX.
Add-Type -AssemblyName System.Drawing
Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
public static class ChartPaint {
    static double Hash(int x, int y, int s) {
        unchecked {
            int h = x * 374761393 + y * 668265263 + s * 2147483647;
            h = (h ^ (h >> 13)) * 1274126177;
            return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0;
        }
    }
    static double Smooth(double x, double y, int s) {
        int x0 = (int)Math.Floor(x), y0 = (int)Math.Floor(y);
        double fx = x - x0, fy = y - y0;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        double a = Hash(x0, y0, s), b = Hash(x0 + 1, y0, s), c = Hash(x0, y0 + 1, s), d = Hash(x0 + 1, y0 + 1, s);
        return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
    }
    public static double Fbm(double x, double y, int s) {
        double v = 0, amp = 0.5, f = 1;
        for (int i = 0; i < 4; i++) { v += amp * Smooth(x * f, y * f, s + i * 31); amp *= 0.5; f *= 2; }
        return v;
    }
    static int C(double v) { return Math.Max(0, Math.Min(255, (int)v)); }
    // the dark board, its planks running across
    public static void Board(Bitmap b) {
        for (int y = 0; y < b.Height; y++) for (int x = 0; x < b.Width; x++) {
            double g = Fbm(x * 0.02, y * 0.25, 3) * 0.6 + Fbm(x * 0.08, y * 0.9, 4) * 0.4;
            double k = 0.75 + 0.5 * g;
            if (y % 64 == 0) k *= 0.6;
            b.SetPixel(x, y, Color.FromArgb(255, C(58 * k), C(38 * k), C(24 * k)));
        }
    }
    // aged parchment inside (x0, y0)-(x1, y1): mottled, darker and burnt toward its ragged edges
    public static void Parchment(Bitmap b, int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
            double edge = Math.Min(Math.Min(x - x0, x1 - 1 - x), Math.Min(y - y0, y1 - 1 - y));
            double rag = 3 + 4 * Fbm(x * 0.12, y * 0.12, 9);
            if (edge < rag - 2) continue;
            double m = Fbm(x * 0.03, y * 0.03, 5) * 0.7 + Fbm(x * 0.2, y * 0.2, 6) * 0.3;
            double r = 226 + 24 * (m - 0.5), g = 206 + 22 * (m - 0.5), bl = 158 + 20 * (m - 0.5);
            double burn = Math.Max(0, 1 - (edge - rag + 2) / 22.0);
            r -= 120 * burn * burn; g -= 120 * burn * burn; bl -= 95 * burn * burn;
            if (Hash(x, y, 7) < 0.012) { r -= 30; g -= 30; bl -= 25; }
            if (Fbm(x * 0.05, y * 0.05, 8) > 0.72) { r -= 18; g -= 22; bl -= 30; }
            b.SetPixel(x, y, Color.FromArgb(255, C(r), C(g), C(bl)));
        }
    }
    // a frame's backdrop: pale cream, lit from the middle, browning to its corners
    public static void Backdrop(Bitmap b, int x0, int y0, int x1, int y1) {
        double cx = (x0 + x1) / 2.0, cy = (y0 + y1) / 2.0 - (y1 - y0) * 0.08;
        double rx = (x1 - x0) * 0.75, ry = (y1 - y0) * 0.62;
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
            double d = Math.Sqrt(Math.Pow((x - cx) / rx, 2) + Math.Pow((y - cy) / ry, 2));
            double t = Math.Min(1, d);
            double m = Fbm(x * 0.08, y * 0.08, 11);
            double r = 250 - 70 * t * t + 10 * (m - 0.5), g = 240 - 82 * t * t + 10 * (m - 0.5), bl = 214 - 100 * t * t + 8 * (m - 0.5);
            b.SetPixel(x, y, Color.FromArgb(255, C(r), C(g), C(bl)));
        }
    }
    // brass: a little brushed, lighter along its top
    public static void Brass(Bitmap b, int x0, int y0, int x1, int y1) {
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) {
            double t = (double)(y - y0) / Math.Max(1, y1 - y0);
            double k = 1.15 - 0.35 * t + 0.08 * (Fbm(x * 0.5, y * 0.05, 13) - 0.5);
            bool rim = x == x0 || y == y0 || x == x1 - 1 || y == y1 - 1;
            if (rim) k = 0.55;
            b.SetPixel(x, y, Color.FromArgb(255, C(196 * k), C(152 * k), C(70 * k)));
        }
    }
}
'@

$root = 'C:\Users\alexh\Desktop\ProjectCapitalism2\src\main\resources\assets\capitalism\textures\block'
$BW = 7; $BH = 4; $PX = 64; $W = [int]($BW * $PX); $H = [int]($BH * $PX)
$bmp = New-Object Drawing.Bitmap $W,$H,([Drawing.Imaging.PixelFormat]::Format32bppArgb)
[ChartPaint]::Board($bmp)
[ChartPaint]::Parchment($bmp, 6, 5, $W - 6, $H - 4)
$g = [Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = 'None'

# the rule under the title: a thick and a thin line, a diamond in the middle and at each end
$ink = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 74, 30, 20))
$ruleY = [int](($BH - 3.24) * $PX)
$g.FillRectangle($ink, 40, $ruleY, $W - 80, 2)
$g.FillRectangle($ink, 56, $ruleY + 4, $W - 112, 1)
foreach ($cx in @(36, ([int]($W / 2)), ($W - 36))) {
  $g.FillPolygon($ink, [Drawing.Point[]]@((New-Object Drawing.Point ($cx - 4), ($ruleY + 1)), (New-Object Drawing.Point $cx, ($ruleY - 3)),
    (New-Object Drawing.Point ($cx + 4), ($ruleY + 1)), (New-Object Drawing.Point $cx, ($ruleY + 5))))
}

# the nine frames: five on top, four under, each row centred (client/BossChartRenderer.frameLeft / picBottom)
$frameW = 1.2; $gap = 1.0 / 6.0; $picH = 1.2; $inset = 0.07
$rowBottom = @(1.98, 0.38); $plateDrop = 0.04; $plateH = 0.24; $box = 0.2
$frameDark = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 44, 26, 14))
$frameMid = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 82, 50, 28))
$gold = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 214, 170, 70))
$shadow = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(90, 40, 20, 5))
$boxEdge = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 52, 34, 20))
$boxFill = New-Object Drawing.SolidBrush ([Drawing.Color]::FromArgb(255, 246, 238, 216))
for ($i = 0; $i -lt 9; $i++) {
  if ($i -lt 5) { $row = 0; $col = $i; $n = 5 } else { $row = 1; $col = $i - 5; $n = 4 }
  $span = $n * $frameW + ($n - 1) * $gap
  $left = -$span / 2 + $col * ($frameW + $gap) + $BW / 2
  $bottom = $rowBottom[$row]
  $x0 = [int]($left * $PX); $x1 = [int](($left + $frameW) * $PX)
  $y0 = [int](($BH - $bottom - $picH) * $PX); $y1 = [int](($BH - $bottom) * $PX)
  $g.FillRectangle($shadow, $x0 + 2, $y0 + 3, $x1 - $x0, $y1 - $y0)
  $g.FillRectangle($frameDark, $x0, $y0, $x1 - $x0, $y1 - $y0)
  $g.FillRectangle($frameMid, $x0 + 1, $y0 + 1, $x1 - $x0 - 2, $y1 - $y0 - 2)
  $in = [int]($inset * $PX)
  $g.FillRectangle($gold, $x0 + $in - 1, $y0 + $in - 1, $x1 - $x0 - 2 * $in + 2, $y1 - $y0 - 2 * $in + 2)
  $g.Flush()
  [ChartPaint]::Backdrop($bmp, $x0 + $in, $y0 + $in, $x1 - $in, $y1 - $in)
  foreach ($c in @(@(($x0 + 1), ($y0 + 1)), @(($x1 - 3), ($y0 + 1)), @(($x0 + 1), ($y1 - 3)), @(($x1 - 3), ($y1 - 3)))) { $g.FillRectangle($gold, $c[0], $c[1], 2, 2) }
  # the brass plate under it, a tick box at its right end
  $py0 = [int](($BH - $bottom + $plateDrop) * $PX); $py1 = [int](($BH - $bottom + $plateDrop + $plateH) * $PX)
  $g.Flush()
  [ChartPaint]::Brass($bmp, $x0, $py0, $x1, $py1)
  $plateMid = $bottom - $plateDrop - $plateH / 2
  $bx0 = [int](($left + $frameW - $box - 0.04) * $PX); $bx1 = [int](($left + $frameW - 0.04) * $PX)
  $by0 = [int](($BH - $plateMid - $box / 2) * $PX); $by1 = [int](($BH - $plateMid + $box / 2) * $PX)
  $g.FillRectangle($boxEdge, $bx0, $by0, $bx1 - $bx0, $by1 - $by0)
  $g.FillRectangle($boxFill, $bx0 + 2, $by0 + 2, $bx1 - $bx0 - 4, $by1 - $by0 - 4)
}
$g.Dispose()
$bmp.Save((Join-Path $root 'boss_chart.png'), [Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

# the tick: a fat green check, dark-edged, drawn a little past its box like a quick hand
$t = New-Object Drawing.Bitmap 64,64,([Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [Drawing.Graphics]::FromImage($t)
$g.SmoothingMode = 'AntiAlias'
$pts = [Drawing.Point[]]@((New-Object Drawing.Point 8, 36), (New-Object Drawing.Point 22, 52), (New-Object Drawing.Point 56, 8))
$edge = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(255, 14, 52, 16)), 13
$edge.LineJoin = 'Round'; $edge.StartCap = 'Round'; $edge.EndCap = 'Round'
$g.DrawLines($edge, $pts)
$fill = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(255, 60, 176, 52)), 8
$fill.LineJoin = 'Round'; $fill.StartCap = 'Round'; $fill.EndCap = 'Round'
$g.DrawLines($fill, $pts)
$hi = New-Object Drawing.Pen ([Drawing.Color]::FromArgb(255, 140, 230, 110)), 2
$g.DrawLines($hi, [Drawing.Point[]]@((New-Object Drawing.Point 11, 35), (New-Object Drawing.Point 22, 47), (New-Object Drawing.Point 53, 10)))
$g.Dispose()
# hard edges for Minecraft's cutout: each pixel fully there or not
for ($y = 0; $y -lt 64; $y++) { for ($x = 0; $x -lt 64; $x++) { $c = $t.GetPixel($x, $y); if ($c.A -lt 110) { $t.SetPixel($x, $y, [Drawing.Color]::FromArgb(0, 0, 0, 0)) } else { $t.SetPixel($x, $y, [Drawing.Color]::FromArgb(255, $c.R, $c.G, $c.B)) } } }
$t.Save((Join-Path $root 'boss_chart_tick.png'), [Drawing.Imaging.ImageFormat]::Png)
$t.Dispose()
'saved'
