package com.fanmod.powerring;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Настройка урона и расхода энергии. */
public class SettingsScreen extends Screen {
    private static int selected;

    public SettingsScreen() {
        super(Component.translatable("screen.powerring.settings"));
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
    }

    private void change(int action, int step) {
        Network.ConfigMessage config = ClientState.config;
        if (config == null) return;
        int old = action == Network.SET_COST ? config.costs()[selected] : Math.round(config.damages()[selected]);
        Network.CHANNEL.sendToServer(new Network.KeyMessage(action, selected, Math.max(0, old + step)));
    }

    @Override
    protected void init() {
        int cx = width / 2;
        int count = Ability.values().length;
        button("<", cx - 100, 40, 20, () -> selected = Math.floorMod(selected - 1, count));
        button(">", cx + 80, 40, 20, () -> selected = Math.floorMod(selected + 1, count));

        button("-5", cx - 100, 90, 28, () -> change(Network.SET_DAMAGE, -5));
        button("-1", cx - 68, 90, 28, () -> change(Network.SET_DAMAGE, -1));
        button("+1", cx + 40, 90, 28, () -> change(Network.SET_DAMAGE, 1));
        button("+5", cx + 72, 90, 28, () -> change(Network.SET_DAMAGE, 5));

        button("-10", cx - 100, 140, 28, () -> change(Network.SET_COST, -10));
        button("-1", cx - 68, 140, 28, () -> change(Network.SET_COST, -1));
        button("+1", cx + 40, 140, 28, () -> change(Network.SET_COST, 1));
        button("+10", cx + 72, 140, 28, () -> change(Network.SET_COST, 10));

        addRenderableWidget(Button.builder(Component.translatable("screen.powerring.reset"),
                        b -> Network.CHANNEL.sendToServer(new Network.KeyMessage(Network.RESET, selected, 0)))
                .bounds(cx - 100, 180, 96, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("screen.powerring.back"),
                        b -> Minecraft.getInstance().setScreen(new AbilityScreen()))
                .bounds(cx + 4, 180, 96, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int cx = width / 2;
        Ability ability = Ability.byIndex(selected);
        graphics.drawCenteredString(font, title, cx, 16, 0x9CFFB8);
        graphics.blit(ClientSetup.icon(ability), cx - 60, 42, 0, 0, 16, 16, 16, 16);
        graphics.drawCenteredString(font, Component.translatable(ability.key()), cx + 6, 46, 0xFFFFFF);

        Network.ConfigMessage config = ClientState.config;
        if (config != null) {
            graphics.drawCenteredString(font, Component.translatable("screen.powerring.damage"), cx, 76, 0xAAAAAA);
            graphics.drawCenteredString(font, Component.literal(String.valueOf(Math.round(config.damages()[selected]))),
                    cx, 96, 0x9CFFB8);
            graphics.drawCenteredString(font, Component.translatable("screen.powerring.energy"), cx, 126, 0xAAAAAA);
            graphics.drawCenteredString(font, Component.literal(String.valueOf(config.costs()[selected])),
                    cx, 146, 0x9CFFB8);
            if (!config.canEdit()) {
                graphics.drawCenteredString(font, Component.translatable("screen.powerring.locked"), cx, 210,
                        0xFF8080);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
