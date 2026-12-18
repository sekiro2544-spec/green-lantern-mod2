package com.fanmod.powerring;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Круговое меню способностей. */
public class AbilityScreen extends Screen {
    public AbilityScreen() {
        super(Component.translatable("screen.powerring.abilities"));
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("screen.powerring.settings"),
                        button -> Minecraft.getInstance().setScreen(new SettingsScreen()))
                .bounds(width - 108, height - 28, 100, 20).build());
    }

    private int tileX(int i) {
        double angle = Math.PI * 2 * i / Ability.values().length - Math.PI / 2;
        return width / 2 + (int) (Math.cos(angle) * radius());
    }

    private int tileY(int i) {
        double angle = Math.PI * 2 * i / Ability.values().length - Math.PI / 2;
        return height / 2 + (int) (Math.sin(angle) * radius());
    }

    private int radius() {
        return Math.min(96, height / 2 - 18);
    }

    private int hovered(double mouseX, double mouseY) {
        for (int i = 0; i < Ability.values().length; i++) {
            if (Math.abs(mouseX - tileX(i)) <= 15 && Math.abs(mouseY - tileY(i)) <= 15) return i;
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        Network.StateMessage state = minecraft.player == null ? null
                : ClientState.PLAYERS.get(minecraft.player.getUUID());
        int current = state == null ? -1 : state.ability();
        int hover = hovered(mouseX, mouseY);

        for (int i = 0; i < Ability.values().length; i++) {
            int x = tileX(i);
            int y = tileY(i);
            int size = i == hover ? 15 : 13;
            int border = i == current ? 0xFFFFFFFF : i == hover ? 0xFF66FF99 : 0xFF1F8F4A;
            graphics.fill(x - size, y - size, x + size, y + size, border);
            graphics.fill(x - size + 1, y - size + 1, x + size - 1, y + size - 1, 0xEE03200F);
            graphics.blit(ClientSetup.icon(Ability.byIndex(i)), x - 8, y - 8, 0, 0, 16, 16, 16, 16);
        }

        int shown = hover >= 0 ? hover : current;
        if (shown >= 0) {
            Ability ability = Ability.byIndex(shown);
            graphics.drawCenteredString(font, Component.translatable(ability.key()), width / 2, height / 2 - 10,
                    0x9CFFB8);
            Network.ConfigMessage config = ClientState.config;
            if (config != null) {
                graphics.drawCenteredString(font, Component.translatable("screen.powerring.cost",
                        config.costs()[shown]), width / 2, height / 2 + 4, 0xAAAAAA);
            }
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int hover = hovered(mouseX, mouseY);
        if (hover >= 0) {
            Network.CHANNEL.sendToServer(new Network.KeyMessage(Network.SELECT, hover, 0));
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
