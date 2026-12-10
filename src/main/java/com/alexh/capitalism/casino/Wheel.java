package com.alexh.capitalism.casino;

import java.util.List;

// The Big Wheel's rules (Casino.md): a betting wheel that never stops. Every round: bets are open for BETTING_TICKS
// (30 seconds), the wheel spins (a random distance over a random 11-15 seconds), shows where it landed for RESULT_TICKS,
// and the next round starts.
// 25 segments: 1 (twelve of them), 3 (six), 5 (four), 10 (two), 20 (one). Bet on a number: if the wheel lands on it you
// get your bet back AND your bet times that number (10 gold on 5: 60 back). Everything else is lost.
// So each number pays about 96% back on average (10: 88%, 20: 84%): the house's edge.
public final class Wheel {

    // the numbers you can bet on, in the betting screen's order
    public static final int[] NUMBERS = {1, 3, 5, 10, 20};
    // the 25 segments round the wheel, clockwise from the top (the pointer), spread so the big ones are apart
    public static final int[] SEGMENTS = {20, 1, 3, 1, 5, 1, 3, 1, 10, 1, 3, 1, 5, 1, 3, 1, 5, 1, 10, 1, 3, 1, 5, 3, 1};
    // each number's colour (on the wheel and in the screen)
    // (faded paint: bone, moss, slate blue, plum, ochre; tools/make_casino.ps1 paints the wheel the same)
    public static final int[] COLORS = {0xC4B89C, 0x4E663E, 0x3C4C6A, 0x603C54, 0xAC8034};

    public static final int BETTING_TICKS = 20 * 30;
    // how long a spin takes: random, every spin (11-15 seconds), and how far: random too (MIN_TURNS-MAX_TURNS whole turns
    // and any part of one more). Where it lands is simply where that leaves it: nothing is scripted per number.
    public static final int SPIN_MIN_TICKS = 20 * 11, SPIN_MAX_TICKS = 20 * 15;
    public static final int MIN_TURNS = 5, MAX_TURNS = 8;
    public static final int RESULT_TICKS = 20 * 4;
    // how far a seat can be from its wheel (blocks)
    public static final double SEAT_RANGE = 16.0;

    public enum Phase { BETTING, SPINNING, RESULT }

    private Wheel() {
    }

    // which of NUMBERS (0..4) this number is
    public static int indexOf(int number) {
        for (int i = 0; i < NUMBERS.length; i++) if (NUMBERS[i] == number) return i;
        return -1;
    }

    public static int color(int number) {
        int i = indexOf(number);
        return i < 0 ? 0xFFFFFF : COLORS[i];
    }

    // what a bet of `gold` on a winning `number` pays back (the bet itself and the winnings)
    public static long payout(int number, long gold) {
        return gold * (number + 1L);
    }

    // how many segments show this number
    public static int count(int number) {
        int n = 0;
        for (int s : SEGMENTS) if (s == number) n++;
        return n;
    }

    // where the wheel is turned to (degrees): at `rest` while bets are open, `rest + distance` once it's landed, and in
    // between easing out over `spinTicks`: fast at first, then slower and slower, the last pegs creeping past (quartic)
    public static float angle(Phase phase, float rest, float distance, int spinTicks, float ticksIntoPhase) {
        if (phase == Phase.BETTING) return rest;
        if (phase == Phase.RESULT) return rest + distance;
        float q = Math.min(1.0F, ticksIntoPhase / Math.max(1, spinTicks));
        float eased = 1.0F - (float) Math.pow(1.0F - q, 4);
        return rest + distance * eased;
    }

    // how far the pointer is kicked aside by the peg that just went past (0..1)
    public static float pegKick(float angle) {
        float seg = 360.0F / SEGMENTS.length;
        float f = (angle / seg + 0.5F) % 1.0F;
        if (f < 0) f += 1.0F;
        return Math.max(0.0F, 1.0F - f / 0.3F);
    }

    // the segment under the pointer when the wheel is turned this far. The wheel turns CLOCKWISE as you look at it (the
    // renderer's +Z turn after its (-1,-1,1) flip) and the segments are drawn clockwise from the top, so turning it by
    // `angle` brings the segment that was `angle` degrees ANTI-clockwise of the top under the pointer.
    public static int segmentAt(float angle) {
        float seg = 360.0F / SEGMENTS.length;
        int i = Math.round(-angle / seg) % SEGMENTS.length;
        return i < 0 ? i + SEGMENTS.length : i;
    }

    public static final List<String> LABELS = List.of("1", "3", "5", "10", "20");
}
