package dev.blissre;

import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;

public enum Gem {
    ASTRA(0x6A0BB8), FIRE(0xFF7700), FLUX(0x5ED7FF), LIFE(0xFF4F8B),
    PUFF(0xE8F4FF), SPEED(0xFFE13B), STRENGTH(0xC1121F), WEALTH(0x2ECC71);

    final int rgb;
    Gem(int rgb) { this.rgb = rgb; }
    String title() { return name().charAt(0) + name().substring(1).toLowerCase() + " Gem"; }
    String key() { return name().toLowerCase(); }
    TextColor color() { return TextColor.color(rgb); }
    Color bukkit() { return Color.fromRGB(rgb); }
}
