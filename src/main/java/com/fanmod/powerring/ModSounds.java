package com.fanmod.powerring;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Свои звуки энергии. Файлы лежат в assets/powerring/sounds. */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PowerRingMod.MODID);

    public static final RegistryObject<SoundEvent> SHOT = reg("shot");
    public static final RegistryObject<SoundEvent> BEAM = reg("beam");
    public static final RegistryObject<SoundEvent> CHARGE = reg("charge");
    public static final RegistryObject<SoundEvent> SHIELD = reg("shield");
    public static final RegistryObject<SoundEvent> IMPACT = reg("impact");
    public static final RegistryObject<SoundEvent> WHOOSH = reg("whoosh");
    public static final RegistryObject<SoundEvent> CATCH = reg("catch");
    public static final RegistryObject<SoundEvent> SUMMON = reg("summon");
    public static final RegistryObject<SoundEvent> BLOCK = reg("block");
    public static final RegistryObject<SoundEvent> GUN = reg("gun");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                new ResourceLocation(PowerRingMod.MODID, name)));
    }

    private ModSounds() {
    }
}
