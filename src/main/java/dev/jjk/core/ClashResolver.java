package dev.jjk.core;

/** Domain clash score. Activation order is deliberately not an input. */
public final class ClashResolver {
    public enum Result { FIRST, SECOND, DRAW }
    /** damage: health removed from the rival; pulses: timed sneaks (0-3); energy and mastery: 0-1. */
    public record Side(double damage, int pulses, double energy, double mastery) {
        public double score() {
            return Math.min(damage, 20) * 2.5 + Math.min(pulses, 3) * 10 + clamp(energy) * 15 + clamp(mastery) * 5;
        }
        private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }
    }
    private ClashResolver() {}

    public static Result resolve(Side a, Side b, double drawMargin) {
        double diff = a.score() - b.score();
        if (Math.abs(diff) <= drawMargin) return Result.DRAW;
        return diff > 0 ? Result.FIRST : Result.SECOND;
    }
}
