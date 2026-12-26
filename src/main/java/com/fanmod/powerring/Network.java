package com.fanmod.powerring;

import java.util.UUID;
import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private static final String VERSION = "6";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(PowerRingMod.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    // Действия клавиш и меню
    public static final int START = 0;
    public static final int STOP = 1;
    public static final int REMOVE = 2;
    public static final int SELECT = 3;
    public static final int SET_COST = 4;
    public static final int SET_DAMAGE = 5;
    public static final int RESET = 6;
    public static final int SUIT = 7;

    // Виды эффектов
    public static final int BOLT = 0;
    public static final int BURST = 1;
    public static final int FIST = 2;
    public static final int HAMMER = 3;
    public static final int NOVA = 4;
    public static final int DASH = 5;
    public static final int SUMMON = 6;
    public static final int FLASH = 7;
    public static final int SONIC = 8;
    public static final int CHARGED = 9;
    public static final int TRACER = 10;
    public static final int ARROW = 11;
    public static final int CAGE = 12;
    public static final int SUITUP = 13;

    public static void register() {
        CHANNEL.messageBuilder(KeyMessage.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder(KeyMessage::encode).decoder(KeyMessage::decode)
                .consumerMainThread(KeyMessage::handle).add();
        CHANNEL.messageBuilder(StateMessage.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(StateMessage::encode).decoder(StateMessage::decode)
                .consumerMainThread(StateMessage::handle).add();
        CHANNEL.messageBuilder(EffectMessage.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(EffectMessage::encode).decoder(EffectMessage::decode)
                .consumerMainThread(EffectMessage::handle).add();
        CHANNEL.messageBuilder(ConfigMessage.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ConfigMessage::encode).decoder(ConfigMessage::decode)
                .consumerMainThread(ConfigMessage::handle).add();
    }

    public static void sync(ServerPlayer player) {
        Abilities.Session s = Abilities.session(player);
        int flags = (s.beam ? Abilities.FLAG_BEAM : 0) | (s.shield ? Abilities.FLAG_SHIELD : 0)
                | (s.domeUntil > player.serverLevel().getGameTime() ? Abilities.FLAG_DOME : 0)
                | (s.catching ? Abilities.FLAG_CATCH : 0)
                | (s.charge > 0 ? Abilities.FLAG_CHARGE : 0)
                | (s.charge > 0 && s.lamp != null ? Abilities.FLAG_CHARGE_BLOCK : 0)
                | (player.getPersistentData().getBoolean("powerring_boost") ? Abilities.FLAG_BOOST : 0);
        long lamp = s.lamp == null ? 0L : s.lamp.asLong();
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new StateMessage(
                player.getUUID(), RingData.isWearing(player), player.getAbilities().flying,
                RingData.getEnergy(player), RingData.getAbility(player).ordinal(), flags, s.grabbedId, lamp,
                RingData.getCorps(player).ordinal(), RingData.isSuit(player)));
    }

    public static void effect(ServerPlayer player, int type, Vec3 from, Vec3 to, int life) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new EffectMessage(type, player.getUUID(), from.x, from.y, from.z, to.x, to.y, to.z, life,
                        RingData.getCorps(player).ordinal()));
    }

    /** Эффект от существа, не игрока, например от врага Корпуса. */
    public static void effectFrom(net.minecraft.world.entity.Entity source, Corps corps, int type, Vec3 from, Vec3 to,
                                  int life) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> source),
                new EffectMessage(type, source.getUUID(), from.x, from.y, from.z, to.x, to.y, to.z, life,
                        corps.ordinal()));
    }

    private static boolean canEdit(ServerPlayer player) {
        return player.hasPermissions(2) || player.server.isSingleplayerOwner(player.getGameProfile());
    }

    public static void sendConfig(ServerPlayer player) {
        int count = Ability.values().length;
        int[] costs = new int[count];
        float[] damages = new float[count];
        for (Ability ability : Ability.values()) {
            costs[ability.ordinal()] = ability.cost();
            damages[ability.ordinal()] = ability.damage();
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ConfigMessage(costs, damages, canEdit(player)));
    }

    public record KeyMessage(int action, int ability, int value) {
        static void encode(KeyMessage m, FriendlyByteBuf buffer) {
            buffer.writeVarInt(m.action);
            buffer.writeVarInt(m.ability);
            buffer.writeInt(m.value);
        }

        static KeyMessage decode(FriendlyByteBuf buffer) {
            return new KeyMessage(buffer.readVarInt(), buffer.readVarInt(), buffer.readInt());
        }

        static void handle(KeyMessage m, Supplier<NetworkEvent.Context> context) {
            ServerPlayer player = context.get().getSender();
            if (player == null) return;
            Ability ability = Ability.byIndex(m.ability);

            if (m.action == SET_COST || m.action == SET_DAMAGE || m.action == RESET) {
                if (!canEdit(player)) return;
                if (m.action == SET_COST) Config.setCost(ability, m.value);
                if (m.action == SET_DAMAGE) Config.setDamage(ability, m.value);
                if (m.action == RESET) {
                    Config.setCost(ability, ability.defaultCost);
                    Config.setDamage(ability, ability.defaultDamage);
                }
                sendConfig(player);
                return;
            }

            if (!RingData.isWearing(player)) return;
            if (m.action == START) {
                Abilities.start(player);
            } else if (m.action == STOP) {
                Abilities.stop(player);
            } else if (m.action == SELECT) {
                Abilities.stop(player);
                RingData.setAbility(player, ability);
                player.displayClientMessage(Component.translatable(ability.key()), true);
            } else if (m.action == SUIT) {
                boolean on = !RingData.isSuit(player);
                RingData.setSuit(player, on);
                Vec3 at = player.position();
                effect(player, SUITUP, at, at, 24);
                player.serverLevel().playSound(null, player.blockPosition(), ModSounds.SUMMON.get(),
                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, on ? 1.2F : 0.8F);
                player.displayClientMessage(Component.translatable(on ? "message.powerring.suit_on"
                        : "message.powerring.suit_off"), true);
            } else if (m.action == REMOVE) {
                RingData.setSuit(player, false);
                ItemStack ring = RingData.getRing(player);
                RingData.setRing(player, ItemStack.EMPTY);
                Abilities.forget(player.getUUID());
                if (!player.getInventory().add(ring)) player.drop(ring, false);
                player.displayClientMessage(Component.translatable("message.powerring.removed"), true);
            }
            sync(player);
        }
    }

    public record StateMessage(UUID id, boolean worn, boolean flying, int energy, int ability,
                               int flags, int grabbed, long lamp, int corps, boolean suit) {
        static void encode(StateMessage m, FriendlyByteBuf buffer) {
            buffer.writeUUID(m.id);
            buffer.writeBoolean(m.worn);
            buffer.writeBoolean(m.flying);
            buffer.writeVarInt(m.energy);
            buffer.writeVarInt(m.ability);
            buffer.writeVarInt(m.flags);
            buffer.writeInt(m.grabbed);
            buffer.writeLong(m.lamp);
            buffer.writeVarInt(m.corps);
            buffer.writeBoolean(m.suit);
        }

        static StateMessage decode(FriendlyByteBuf buffer) {
            return new StateMessage(buffer.readUUID(), buffer.readBoolean(), buffer.readBoolean(),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readInt(), buffer.readLong(),
                    buffer.readVarInt(), buffer.readBoolean());
        }

        static void handle(StateMessage m, Supplier<NetworkEvent.Context> context) {
            ClientState.PLAYERS.put(m.id, m);
        }
    }

    public record EffectMessage(int type, UUID owner, double x1, double y1, double z1,
                                double x2, double y2, double z2, int life, int corps) {
        static void encode(EffectMessage m, FriendlyByteBuf buffer) {
            buffer.writeVarInt(m.type);
            buffer.writeUUID(m.owner);
            buffer.writeDouble(m.x1);
            buffer.writeDouble(m.y1);
            buffer.writeDouble(m.z1);
            buffer.writeDouble(m.x2);
            buffer.writeDouble(m.y2);
            buffer.writeDouble(m.z2);
            buffer.writeVarInt(m.life);
            buffer.writeVarInt(m.corps);
        }

        static EffectMessage decode(FriendlyByteBuf buffer) {
            return new EffectMessage(buffer.readVarInt(), buffer.readUUID(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                    buffer.readDouble(), buffer.readVarInt(), buffer.readVarInt());
        }

        static void handle(EffectMessage m, Supplier<NetworkEvent.Context> context) {
            ClientState.add(m);
        }
    }

    public record ConfigMessage(int[] costs, float[] damages, boolean canEdit) {
        static void encode(ConfigMessage m, FriendlyByteBuf buffer) {
            buffer.writeBoolean(m.canEdit);
            for (int i = 0; i < Ability.values().length; i++) {
                buffer.writeVarInt(m.costs[i]);
                buffer.writeFloat(m.damages[i]);
            }
        }

        static ConfigMessage decode(FriendlyByteBuf buffer) {
            boolean canEdit = buffer.readBoolean();
            int count = Ability.values().length;
            int[] costs = new int[count];
            float[] damages = new float[count];
            for (int i = 0; i < count; i++) {
                costs[i] = buffer.readVarInt();
                damages[i] = buffer.readFloat();
            }
            return new ConfigMessage(costs, damages, canEdit);
        }

        static void handle(ConfigMessage m, Supplier<NetworkEvent.Context> context) {
            ClientState.config = m;
        }
    }
}
