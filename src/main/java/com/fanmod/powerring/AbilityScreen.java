package com.fanmod.powerring;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Меню: сначала категории, внутри категории способности. */
public class AbilityScreen extends Screen {
    private final Ability.Category open;

    public AbilityScreen() {
        this(null);
    }

    public AbilityScreen(Ability.Category open) {
        super(Component.translatable("screen.powerring.abilities"));
        this.open = open;
    }

    private int count() {
        return open == null ? Ability.Category.values().length : open.abilities().size();
    }

    private int radius() {
        return Math.min(open == null ? 70 : 96, height / 2 - 24);
    }

    private int tileX(int i) {
        double angle = Math.PI * 2 * i / count() - Math.PI / 2;
        return width / 2 + (int) (Math.cos(angle) * radius());
    }

    private int tileY(int i) {
        double angle = Math.PI * 2 * i / count() - Math.PI / 2;
        return height / 2 + (int) (Math.sin(angle) * radius());
    }

    private int half() {
        return open == null ? 22 : 15;
    }

    private ResourceLocation icon(int i) {
        if (open == null) {
            return new ResourceLocation(PowerRingMod.MODID,
                    "textures/gui/" + Ability.Category.values()[i].icon + ".png");
        }
        return ClientSetup.icon(open.abilities().get(i));
    }

    private int hovered(double mouseX, double mouseY) {
        int range = half() + 1;
        for (int i = 0; i < count(); i++) {
            if (Math.abs(mouseX - tileX(i)) <= range && Math.abs(mouseY - tileY(i)) <= range) return i;
        }
        return -1;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.translatable("screen.powerring.settings"),
                        button -> Minecraft.getInstance().setScreen(new SettingsScreen()))
                .bounds(width - 108, height - 28, 100, 20).build());
        if (open != null) {
            addRenderableWidget(Button.builder(Component.translatable("screen.powerring.back"),
                            button -> Minecraft.getInstance().setScreen(new AbilityScreen(null)))
                    .bounds(8, height - 28, 100, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        Network.StateMessage state = minecraft.player == null ? null
                : ClientState.PLAYERS.get(minecraft.player.getUUID());
        Ability current = state == null ? null : Ability.byIndex(state.ability());
        int hover = hovered(mouseX, mouseY);
        int half = half();

        graphics.drawCenteredString(font, open == null ? title : Component.translatable(open.key()),
                width / 2, 12, 0x9CFFB8);

        for (int i = 0; i < count(); i++) {
            int x = tileX(i);
            int y = tileY(i);
            boolean active = open == null
                    ? current != null && current.category == Ability.Category.values()[i]
                    : current == open.abilities().get(i);
            int size = i == hover ? half + 2 : half;
            int border = active ? 0xFFFFFFFF : i == hover ? 0xFF66FF99 : 0xFF1F8F4A;
            graphics.fill(x - size, y - size, x + size, y + size, border);
            graphics.fill(x - size + 1, y - size + 1, x + size - 1, y + size - 1, 0xEE03200F);
            int icon = open == null ? 24 : 16;
            graphics.blit(icon(i), x - icon / 2, y - icon / 2, icon, icon, 0, 0, 16, 16, 16, 16);
            if (open == null) {
                Component name = Component.translatable(Ability.Category.values()[i].key());
                graphics.drawCenteredString(font, name, x, y + size + 3, i == hover ? 0xFFFFFF : 0x9CFFB8);
            }
        }

        // Подсказка в центре
        if (open != null) {
            int shown = hover >= 0 ? hover : open.abilities().indexOf(current);
            if (shown >= 0) {
                Ability ability = open.abilities().get(shown);
                graphics.drawCenteredString(font, Component.translatable(ability.key()), width / 2,
                        height / 2 - 10, 0x9CFFB8);
                Network.ConfigMessage config = ClientState.config;
                if (config != null) {
                    graphics.drawCenteredString(font, Component.translatable("screen.powerring.cost",
                            config.costs()[ability.ordinal()]), width / 2, height / 2 + 4, 0xAAAAAA);
                }
            }
        } else if (hover >= 0) {
            List<Ability> list = Ability.Category.values()[hover].abilities();
            graphics.drawCenteredString(font, Component.translatable("screen.powerring.count", list.size()),
                    width / 2, height / 2 - 4, 0xAAAAAA);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int hover = hovered(mouseX, mouseY);
        if (hover >= 0) {
            if (open == null) {
                Minecraft.getInstance().setScreen(new AbilityScreen(Ability.Category.values()[hover]));
            } else {
                Ability ability = open.abilities().get(hover);
                Network.CHANNEL.sendToServer(new Network.KeyMessage(Network.SELECT, ability.ordinal(), 0));
                onClose();
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
