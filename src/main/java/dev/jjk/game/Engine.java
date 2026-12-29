package dev.jjk.game;

import java.util.*;
import java.util.function.IntPredicate;
import java.util.logging.*;

/** All timed effects run from one repeating task instead of one task each. */
public final class Engine {
    private static final class Task {
        UUID owner; String tag; boolean interruptible, dead; int age;
        IntPredicate step; Runnable end;
    }
    private final List<Task> tasks = new ArrayList<>();
    private final Logger log;

    public Engine(Logger log) { this.log = log; }

    /** step returns false to finish early; end always runs exactly once unless cancelled. */
    public void run(UUID owner, String tag, boolean interruptible, IntPredicate step, Runnable end) {
        Task t = new Task();
        t.owner = owner; t.tag = tag; t.interruptible = interruptible; t.step = step; t.end = end;
        tasks.add(t);
    }

    public void forTicks(UUID owner, String tag, int duration, IntPredicate step, Runnable end) {
        run(owner, tag, false, age -> age <= duration && step.test(age), end);
    }

    /** Telegraphed cast: warning every tick, then impact. Interrupting it loses the attack. */
    public void windup(UUID owner, int ticks, java.util.function.IntConsumer warning, Runnable impact) {
        run(owner, "windup", true, age -> {
            if (age >= ticks) { impact.run(); return false; }
            warning.accept(age);
            return true;
        }, () -> {});
    }

    public void tick() {
        for (Task t : List.copyOf(tasks)) {
            if (t.dead) continue;
            boolean keep;
            try { keep = t.step.test(++t.age); }
            catch (RuntimeException e) { log.log(Level.SEVERE, "Effect failed: " + t.tag, e); keep = false; }
            if (!keep && !t.dead) { t.dead = true; t.end.run(); }
        }
        tasks.removeIf(t -> t.dead);
    }

    public boolean has(UUID owner, String tag) {
        return tasks.stream().anyMatch(t -> !t.dead && t.owner.equals(owner) && t.tag.equals(tag));
    }

    /** Drops interruptible casts (Stop, stuns). */
    public void interrupt(UUID owner) {
        for (Task t : List.copyOf(tasks))
            if (!t.dead && t.interruptible && t.owner.equals(owner)) { t.dead = true; t.end.run(); }
    }

    public void stop(UUID owner, String tag) {
        for (Task t : List.copyOf(tasks))
            if (!t.dead && t.owner.equals(owner) && (tag == null || t.tag.equals(tag))) { t.dead = true; t.end.run(); }
    }

    public void clear() {
        for (Task t : List.copyOf(tasks)) if (!t.dead) { t.dead = true; t.end.run(); }
        tasks.clear();
    }
}
