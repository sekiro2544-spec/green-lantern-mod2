package com.fanmod.powerring;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Энергия и урон по умолчанию. В игре меняются в меню настроек. */
public enum Ability {
    BEAM(Category.ATTACK, 15, 4, 0),       // энергия в секунду
    BLAST(Category.ATTACK, 10, 8, 8),
    BARRAGE(Category.ATTACK, 30, 5, 25),
    FIST(Category.ATTACK, 30, 12, 30),
    HAMMER(Category.ATTACK, 40, 16, 35),
    NOVA(Category.ATTACK, 50, 9, 60),
    SHIELD(Category.DEFENSE, 6, 0, 0),     // энергия в секунду
    DOME(Category.DEFENSE, 75, 0, 100),
    WALL(Category.DEFENSE, 50, 0, 40),
    CATCH(Category.DEFENSE, 8, 0, 0),      // энергия в секунду, плюс за каждый пойманный снаряд
    GRAB(Category.UTILITY, 20, 4, 10),
    DASH(Category.UTILITY, 15, 0, 15),
    SWORD(Category.TOOLS, 2, 11, 8),       // энергия за удар
    PICKAXE(Category.TOOLS, 1, 0, 8),
    AXE(Category.TOOLS, 1, 0, 8),
    SHOVEL(Category.TOOLS, 1, 0, 8),
    GUN(Category.TOOLS, 4, 6, 6),          // энергия за выстрел
    BOW(Category.TOOLS, 8, 14, 12),        // энергия за выстрел, пробивает всех на линии
    CAGE(Category.UTILITY, 40, 0, 80);     // клетка на цели, секунды удержания фиксированы

    public enum Category {
        ATTACK("attack", "blast"),
        DEFENSE("defense", "shield"),
        UTILITY("utility", "grab"),
        TOOLS("tools", "pickaxe");

        public final String id;
        public final String icon;

        Category(String id, String icon) {
            this.id = id;
            this.icon = icon;
        }

        public String key() {
            return "category.powerring." + id;
        }

        public List<Ability> abilities() {
            List<Ability> list = new ArrayList<>();
            for (Ability ability : Ability.values()) {
                if (ability.category == this) list.add(ability);
            }
            return list;
        }
    }

    public final Category category;
    public final int defaultCost;
    public final int defaultDamage;
    public final int cooldown;

    Ability(Category category, int cost, int damage, int cooldown) {
        this.category = category;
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
