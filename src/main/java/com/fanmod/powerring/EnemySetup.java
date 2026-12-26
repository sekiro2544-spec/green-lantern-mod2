package com.fanmod.powerring;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/** Общая настройка врагов: характеристики и места появления. */
@Mod.EventBusSubscriber(modid = PowerRingMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class EnemySetup {
    private EnemySetup() {
    }

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        for (Corps corps : PowerRingMod.ENEMY_CORPS) {
            event.put(PowerRingMod.ENEMIES.get(corps).get(), SpectrumEnemy.attributes(corps).build());
        }
    }

    @SubscribeEvent
    public static void spawns(SpawnPlacementRegisterEvent event) {
        for (Corps corps : PowerRingMod.ENEMY_CORPS) {
            RegistryObject<EntityType<SpectrumEnemy>> type = PowerRingMod.ENEMIES.get(corps);
            event.register(type.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    Monster::checkMonsterSpawnRules, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
