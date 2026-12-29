import dev.jjk.core.*;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Logger;

public class CoreTest {
    static int checks;
    static void check(boolean ok, String what) { checks++; if (!ok) throw new AssertionError(what); }

    public static void main(String[] args) throws Exception {
        check(Math.abs(Balance.effective(10) - 1.456) < 1e-9, "raw 10 through P3 netherite");
        for (double d : new double[]{1, 3, 6, 9}) check(Math.abs(Balance.effective(Balance.rawFor(d)) - d) < 1e-6, "inverse " + d);
        System.out.printf("Sharpness IV sword: %.2f, crit %.2f health%n", Balance.effective(10.5), Balance.effective(14.5));

        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        DamageBudget budget = new DamageBudget();
        budget.record(a, 0, 9);
        check(budget.remaining(a, 100, 3000, 12) == 3, "budget");
        check(budget.remaining(a, 3000, 3000, 12) == 12, "budget expires");

        ControlGuard guard = new ControlGuard();
        check(guard.grant(a, 0, 9000, 2000, 8000) == 2000, "cc cap");
        check(guard.grant(a, 9999, 1000, 2000, 8000) == 0, "cc immunity");
        check(guard.grant(a, 10000, 1000, 2000, 8000) == 1000, "cc returns");

        FlashRhythm flash = new FlashRhythm();
        check(!flash.hit(a, b, 0, 1, 13, 15, 400), "first hit");
        check(flash.hit(a, b, 14, 1, 13, 15, 400), "timed hit");
        flash.hit(a, b, 28, 1, 13, 15, 400);
        check(!flash.hit(a, b, 42, 1, 13, 15, 400), "lockout");
        check(!flash.hit(b, a, 0, 0.5f, 13, 15, 400) && !flash.hit(b, a, 14, 1, 13, 15, 400), "spam rejected");

        var strong = new ClashResolver.Side(8, 3, 0.5, 0);
        var weak = new ClashResolver.Side(2, 1, 0.5, 1);
        check(ClashResolver.resolve(strong, weak, 5) == ClashResolver.Result.FIRST, "clash");
        check(ClashResolver.resolve(weak, strong, 5) == ClashResolver.Result.SECOND, "order independent");
        check(ClashResolver.resolve(weak, weak, 5) == ClashResolver.Result.DRAW, "draw");

        Path dir = Files.createTempDirectory("jjk");
        DataStore store = new DataStore(dir, Logger.getAnonymousLogger());
        PlayerData d = store.get(a);
        d.technique = "shrine"; d.xp = 250; d.energy = 70; d.chosen = true; d.bump("kills");
        d.startCooldown("furnace", 1000, 45000);
        check(d.spend(30) && !d.spend(50) && d.energy == 40, "energy");
        store.unload(a);
        PlayerData r = new DataStore(dir, Logger.getAnonymousLogger()).get(a);
        check(r.technique.equals("shrine") && r.xp == 250 && r.energy == 40 && r.chosen && r.stat("kills") == 1, "persist");
        check(r.cooldownLeft("furnace", 2000) == 44000, "cooldown survives relog");
        check(r.level(List.of(0, 100, 250, 500)) == 3, "level");
        System.out.println(checks + " checks passed");
    }
}
