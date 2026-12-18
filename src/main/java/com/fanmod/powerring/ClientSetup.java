package com.fanmod.powerring;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = PowerRingMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    private static final String CATEGORY = "key.categories.powerring";
    public static final KeyMapping USE = new KeyMapping("key.powerring.use", GLFW.GLFW_KEY_R, CATEGORY);
    public static final KeyMapping MENU = new KeyMapping("key.powerring.menu", GLFW.GLFW_KEY_G, CATEGORY);
    public static final KeyMapping REMOVE = new KeyMapping("key.powerring.remove", GLFW.GLFW_KEY_V, CATEGORY);

    public static ResourceLocation icon(Ability ability) {
        return new ResourceLocation(PowerRingMod.MODID, "textures/gui/" + ability.id() + ".png");
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(USE);
        event.register(MENU);
        event.register(REMOVE);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.AddLayers event) {
        for (String skin : event.getSkins()) {
            PlayerRenderer renderer = event.getSkin(skin);
            if (renderer == null) continue;
            boolean slim = "slim".equals(skin);
            HumanoidModel<AbstractClientPlayer> outer = new HumanoidModel<>(event.getEntityModels().bakeLayer(
                    slim ? ModelLayers.PLAYER_SLIM_OUTER_ARMOR : ModelLayers.PLAYER_OUTER_ARMOR));
            HumanoidModel<AbstractClientPlayer> inner = new HumanoidModel<>(event.getEntityModels().bakeLayer(
                    slim ? ModelLayers.PLAYER_SLIM_INNER_ARMOR : ModelLayers.PLAYER_INNER_ARMOR));
            renderer.addLayer(new SuitLayer(renderer, outer, inner));
        }
    }

    @SubscribeEvent
    public static void overlay(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("ring_hud", (gui, graphics, partialTick, width, height) -> draw(graphics));
    }

    private static void draw(GuiGraphics graphics) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        Network.StateMessage state = ClientState.PLAYERS.get(mc.player.getUUID());
        if (state == null || !state.worn()) return;

        Ability ability = Ability.byIndex(state.ability());
        graphics.fill(6, 6, 134, 30, 0xAA001408);
        graphics.fill(6, 6, 134, 7, 0xFF33FF66);
        graphics.blit(icon(ability), 10, 10, 0, 0, 16, 16, 16, 16);
        graphics.drawString(mc.font, Component.translatable(ability.key()), 30, 10, 0x9CFFB8);
        graphics.fill(30, 21, 130, 26, 0xFF06301A);
        graphics.fill(30, 21, 30 + 100 * state.energy() / PowerRingItem.MAX_ENERGY, 26, 0xFF33FF66);
        if ((state.flags() & Abilities.FLAG_CHARGE) != 0) {
            graphics.drawString(mc.font, Component.translatable("hud.powerring.charging",
                    state.energy() * 100 / PowerRingItem.MAX_ENERGY), 8, 46, 0x66FF99);
        }
        graphics.drawString(mc.font, Component.translatable("hud.powerring.keys",
                USE.getTranslatedKeyMessage(), MENU.getTranslatedKeyMessage(),
                REMOVE.getTranslatedKeyMessage()), 8, 34, 0xAAAAAA);
    }
}
