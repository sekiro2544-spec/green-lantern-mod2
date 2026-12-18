package com.fanmod.powerring;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** То, что клиент знает о кольцах и эффектах. */
public final class ClientState {
    public static final Map<UUID, Network.StateMessage> PLAYERS = new HashMap<>();
    public static final List<Fx> EFFECTS = new ArrayList<>();
    // Последний выстрел каждого игрока, для анимации руки
    public static final Map<UUID, Fx> CASTS = new HashMap<>();
    public static Network.ConfigMessage config;

    public static class Fx {
        public final Network.EffectMessage data;
        public int age;

        Fx(Network.EffectMessage data) {
            this.data = data;
        }
    }

    public static void add(Network.EffectMessage message) {
        Fx fx = new Fx(message);
        EFFECTS.add(fx);
        int type = message.type();
        if (type != Network.BURST && type != Network.FLASH && type != Network.SONIC && type != Network.CHARGED) {
            // Удар волной после молота не должен сбивать замах
            Fx old = CASTS.get(message.owner());
            boolean swinging = old != null && old.data.type() == Network.HAMMER && old.age < 14;
            if (!swinging) CASTS.put(message.owner(), new Fx(message));
        }
    }

    public static void tick() {
        for (Fx fx : EFFECTS) fx.age++;
        EFFECTS.removeIf(fx -> fx.age > fx.data.life());
        for (Fx fx : CASTS.values()) fx.age++;
        CASTS.values().removeIf(fx -> fx.age > 14);
    }

    public static void clear() {
        PLAYERS.clear();
        EFFECTS.clear();
        CASTS.clear();
        config = null;
    }
}
