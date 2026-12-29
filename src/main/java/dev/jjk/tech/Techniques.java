package dev.jjk.tech;

import dev.jjk.JJKPlugin;
import java.util.*;

public final class Techniques {
    private final Map<String, Technique> byId = new LinkedHashMap<>();

    public Techniques(JJKPlugin p) {
        for (Technique t : List.of(new Limitless(p), new Shrine(p), new TenShadows(p), new CursedSpeech(p),
                new IdleTransfiguration(p), new BoogieWoogie(p), new BloodManipulation(p), new ProjectionSorcery(p)))
            byId.put(t.id(), t);
    }
    public Technique get(String id) { return byId.get(id); }
    public Collection<Technique> all() { return byId.values(); }
    public Set<String> ids() { return byId.keySet(); }

    public String random(String not) {
        List<String> pool = new ArrayList<>(byId.keySet());
        pool.remove(not);
        return pool.get((int) (Math.random() * pool.size()));
    }
}
