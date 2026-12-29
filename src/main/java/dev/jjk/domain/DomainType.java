package dev.jjk.domain;

import org.bukkit.Color;
import org.bukkit.Material;

public enum DomainType {
    SHRINE("shrine", "Malevolent Shrine", Color.RED, Material.NETHER_BRICKS, false),
    VOID("void", "Unlimited Void", Color.WHITE, Material.BLACK_CONCRETE, true),
    GARDEN("garden", "Chimera Shadow Garden", Color.NAVY, Material.SCULK, true),
    PERFECTION("perfection", "Self-Embodiment of Perfection", Color.FUCHSIA, Material.BONE_BLOCK, true);

    public final String ability, title;
    public final Color color;
    public final Material floor;
    public final boolean barrier;

    DomainType(String ability, String title, Color color, Material floor, boolean barrier) {
        this.ability = ability; this.title = title; this.color = color; this.floor = floor; this.barrier = barrier;
    }
}
