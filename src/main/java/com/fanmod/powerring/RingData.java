package com.fanmod.powerring;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Надетое кольцо хранится в данных игрока и остаётся после смерти. */
public final class RingData {
    private static final String RING = "powerring_ring";
    private static final String ABILITY = "powerring_ability";
    private static final String SUIT = "powerring_suit";

    private static CompoundTag root(Player player) {
        CompoundTag data = player.getPersistentData();
        CompoundTag persisted = data.getCompound(Player.PERSISTED_NBT_TAG);
        data.put(Player.PERSISTED_NBT_TAG, persisted);
        return persisted;
    }

    public static boolean isWearing(Player player) {
        return root(player).contains(RING);
    }

    /** Работает и на клиенте, и на сервере. */
    public static boolean wears(Player player) {
        if (!player.level().isClientSide) return isWearing(player);
        Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
        return state != null && state.worn();
    }

    public static ItemStack getRing(Player player) {
        return isWearing(player) ? ItemStack.of(root(player).getCompound(RING)) : ItemStack.EMPTY;
    }

    public static void setRing(Player player, ItemStack stack) {
        if (stack.isEmpty()) {
            root(player).remove(RING);
        } else {
            root(player).put(RING, stack.save(new CompoundTag()));
        }
    }

    public static Corps getCorps(Player player) {
        ItemStack ring = getRing(player);
        return ring.getItem() instanceof PowerRingItem item ? item.corps : Corps.WILL;
    }

    public static boolean isSuit(Player player) {
        return isWearing(player) && root(player).getBoolean(SUIT);
    }

    public static void setSuit(Player player, boolean on) {
        root(player).putBoolean(SUIT, on);
    }

    public static long getRevive(Player player) {
        return root(player).getLong("powerring_revive");
    }

    public static void setRevive(Player player, long time) {
        root(player).putLong("powerring_revive", time);
    }

    public static int getEnergy(Player player) {
        return isWearing(player) ? PowerRingItem.getEnergy(getRing(player)) : 0;
    }

    public static void setEnergy(Player player, int value) {
        if (!isWearing(player)) return;
        ItemStack ring = getRing(player);
        PowerRingItem.setEnergy(ring, value);
        setRing(player, ring);
    }

    public static Ability getAbility(Player player) {
        return Ability.byIndex(root(player).getInt(ABILITY));
    }

    public static void setAbility(Player player, Ability ability) {
        root(player).putInt(ABILITY, ability.ordinal());
    }
}
