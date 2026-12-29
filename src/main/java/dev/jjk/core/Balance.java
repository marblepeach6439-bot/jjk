package dev.jjk.core;

/** Vanilla armor maths for the reference kit: full Netherite, Protection III on all four pieces. */
public final class Balance {
    public static final double ARMOR = 20, TOUGHNESS = 12, PROTECTION = 12;
    private Balance() {}

    public static double effective(double raw) {
        double defense = Math.min(20, Math.max(ARMOR / 5, ARMOR - raw / (2 + TOUGHNESS / 4)));
        return raw * (1 - defense / 25) * (1 - Math.min(20, PROTECTION) / 25);
    }

    /** Raw damage that deals {@code wanted} health to the reference kit. */
    public static double rawFor(double wanted) {
        if (wanted <= 0) return 0;
        double low = 0, high = 1000;
        for (int i = 0; i < 60; i++) {
            double mid = (low + high) / 2;
            if (effective(mid) < wanted) low = mid; else high = mid;
        }
        return high;
    }

    public static double areaFactor(int targets) {
        return Math.max(0.55, 1 - 0.15 * (Math.max(1, targets) - 1));
    }
}
