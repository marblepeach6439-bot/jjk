package dev.jjk.domain;

import org.bukkit.Location;
import org.bukkit.entity.BlockDisplay;
import java.util.*;

final class Domain {
    final UUID owner;
    final DomainType type;
    final Location center;
    final double radius;
    final BlockDisplay floor;
    final Set<UUID> captured = new HashSet<>(), escaped = new HashSet<>(), stunned = new HashSet<>();
    final Map<UUID, Integer> escaping = new HashMap<>();
    int age, remaining;
    double ownerDamage;
    Clash clash;

    Domain(UUID owner, DomainType type, Location center, double radius, int ticks, BlockDisplay floor) {
        this.owner = owner; this.type = type; this.center = center;
        this.radius = radius; this.remaining = ticks; this.floor = floor;
    }
}
