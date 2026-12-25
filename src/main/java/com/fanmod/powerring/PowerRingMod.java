package com.fanmod.powerring;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(PowerRingMod.MODID)
public class PowerRingMod {
    public static final String MODID = "powerring";

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<Item> POWER_RING = ITEMS.register("power_ring",
            () -> new PowerRingItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SWORD = ITEMS.register("construct_sword", ConstructItems.Sword::new);
    public static final RegistryObject<Item> PICKAXE = ITEMS.register("construct_pickaxe", ConstructItems.Pickaxe::new);
    public static final RegistryObject<Item> AXE = ITEMS.register("construct_axe", ConstructItems.Axe::new);
    public static final RegistryObject<Item> SHOVEL = ITEMS.register("construct_shovel", ConstructItems.Shovel::new);
    public static final RegistryObject<Item> GUN = ITEMS.register("construct_gun", ConstructItems.Gun::new);
    public static final RegistryObject<Item> BOW = ITEMS.register("construct_bow", ConstructItems.Bow::new);

    public static final RegistryObject<Item> SUIT_HELMET = ITEMS.register("suit_helmet",
            () -> new SuitItem(net.minecraft.world.item.ArmorItem.Type.HELMET));
    public static final RegistryObject<Item> SUIT_CHEST = ITEMS.register("suit_chestplate",
            () -> new SuitItem(net.minecraft.world.item.ArmorItem.Type.CHESTPLATE));
    public static final RegistryObject<Item> SUIT_LEGS = ITEMS.register("suit_leggings",
            () -> new SuitItem(net.minecraft.world.item.ArmorItem.Type.LEGGINGS));
    public static final RegistryObject<Item> SUIT_BOOTS = ITEMS.register("suit_boots",
            () -> new SuitItem(net.minecraft.world.item.ArmorItem.Type.BOOTS));

    public static final RegistryObject<Block> POWER_LANTERN = BLOCKS.register("power_lantern",
            () -> new PowerLanternBlock(BlockBehaviour.Properties.of()
                    .strength(2.0F).sound(SoundType.LANTERN).lightLevel(state -> 15).noOcclusion()));

    public static final RegistryObject<Block> CONSTRUCT = BLOCKS.register("construct",
            () -> new ConstructBlock(BlockBehaviour.Properties.of()
                    .strength(2.0F, 1200.0F).sound(SoundType.GLASS).lightLevel(state -> 10)
                    .pushReaction(PushReaction.BLOCK).noLootTable().noOcclusion()));

    public static final RegistryObject<Item> POWER_LANTERN_ITEM = ITEMS.register("power_lantern",
            () -> new LanternItem(POWER_LANTERN.get(), new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.powerring"))
                    .icon(() -> new ItemStack(POWER_RING.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(POWER_RING.get());
                        output.accept(POWER_LANTERN_ITEM.get());
                        output.accept(SUIT_HELMET.get());
                        output.accept(SUIT_CHEST.get());
                        output.accept(SUIT_LEGS.get());
                        output.accept(SUIT_BOOTS.get());
                    })
                    .build());

    public PowerRingMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        ModSounds.SOUNDS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        Network.register();
    }
}
