package com.fanmod.powerring;

import java.util.Locale;

/** Энергия и урон по умолчанию. В игре меняются в меню настроек. */
public enum Ability {
    BEAM(30, 4, 0),       // энергия в секунду
    BLAST(20, 8, 8),
    BARRAGE(60, 5, 25),
    FIST(60, 12, 30),
    HAMMER(80, 16, 35),
    NOVA(100, 9, 60),
    SHIELD(12, 0, 0),     // энергия в секунду
    DOME(150, 0, 100),
    WALL(100, 0, 40),
    GRAB(40, 4, 10),
    DASH(30, 0, 15),
    SWORD(3, 11, 8),      // энергия за удар
    PICKAXE(2, 0, 8),
    AXE(2, 0, 8),
    SHOVEL(1, 0, 8);

    public final int defaultCost;
    public final int defaultDamage;
    public final int cooldown;

    Ability(int cost, int damage, int cooldown) {
        this.defaultCost = cost;
        this.defaultDamage = damage;
        this.cooldown = cooldown;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String key() {
        return "ability.powerring." + id();
    }

    public int cost() {
        return Config.COST[ordinal()].get();
    }

    public float damage() {
        return Config.DAMAGE[ordinal()].get().floatValue();
    }

    public static Ability byIndex(int index) {
        return values()[Math.floorMod(index, values().length)];
    }
}
