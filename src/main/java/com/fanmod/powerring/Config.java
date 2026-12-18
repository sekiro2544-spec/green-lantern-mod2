package com.fanmod.powerring;

import net.minecraftforge.common.ForgeConfigSpec;

/** Файл config/powerring-common.toml */
public final class Config {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue[] COST = new ForgeConfigSpec.IntValue[Ability.values().length];
    public static final ForgeConfigSpec.DoubleValue[] DAMAGE = new ForgeConfigSpec.DoubleValue[Ability.values().length];

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        for (Ability ability : Ability.values()) {
            builder.push(ability.id());
            COST[ability.ordinal()] = builder.defineInRange("energy", ability.defaultCost, 0, 1000);
            DAMAGE[ability.ordinal()] = builder.defineInRange("damage", (double) ability.defaultDamage, 0.0D, 1000.0D);
            builder.pop();
        }
        SPEC = builder.build();
    }

    public static void setCost(Ability ability, int value) {
        COST[ability.ordinal()].set(Math.max(0, Math.min(1000, value)));
        COST[ability.ordinal()].save();
    }

    public static void setDamage(Ability ability, double value) {
        DAMAGE[ability.ordinal()].set(Math.max(0.0D, Math.min(1000.0D, value)));
        DAMAGE[ability.ordinal()].save();
    }
}
