package dev.jjk.domain;

final class Clash {
    final Domain first, second;
    final double[] damage = new double[2];
    final int[] pulses = new int[2], answered = {-1, -1};
    final long[] lastSneak = {-100, -100};
    int age;

    Clash(Domain first, Domain second) { this.first = first; this.second = second; }

    /** Three pulses at 2s, 3.5s and 5s, each open for half a second; -1 when closed. */
    int pulse() {
        for (int i = 0; i < 3; i++) if (age >= 40 + i * 30 && age < 50 + i * 30) return i;
        return -1;
    }
}
