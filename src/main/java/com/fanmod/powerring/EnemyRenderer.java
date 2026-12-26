package com.fanmod.powerring;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Враг выглядит как носитель кольца: броня цвета Корпуса и бегущее свечение. */
public class EnemyRenderer extends HumanoidMobRenderer<SpectrumEnemy, HumanoidModel<SpectrumEnemy>> {
    private final ResourceLocation texture;

    public EnemyRenderer(EntityRendererProvider.Context context, Corps corps) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
        this.texture = new ResourceLocation(PowerRingMod.MODID, "textures/entity/enemy/" + corps.id + ".png");
        addLayer(new Glow(this, corps));
    }

    @Override
    public ResourceLocation getTextureLocation(SpectrumEnemy enemy) {
        return texture;
    }

    private static class Glow extends RenderLayer<SpectrumEnemy, HumanoidModel<SpectrumEnemy>> {
        private static final ResourceLocation[] FRAMES = new ResourceLocation[8];

        static {
            for (int i = 0; i < 8; i++) {
                FRAMES[i] = new ResourceLocation(PowerRingMod.MODID, "textures/entity/suit/suit_full_g" + i + ".png");
            }
        }

        private final Corps corps;

        Glow(RenderLayerParent<SpectrumEnemy, HumanoidModel<SpectrumEnemy>> parent, Corps corps) {
            super(parent);
            this.corps = corps;
        }

        @Override
        public void render(PoseStack stack, MultiBufferSource buffers, int light, SpectrumEnemy enemy,
                           float limbSwing, float limbSwingAmount, float partialTick, float age,
                           float headYaw, float headPitch) {
            if (enemy.isInvisible()) return;
            int frame = Math.floorMod((int) (age * 0.5F), 8);
            int c = corps.glow;
            getParentModel().renderToBuffer(stack, buffers.getBuffer(RenderType.eyes(FRAMES[frame])),
                    Draw.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, (c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F,
                    (c & 255) / 255.0F, 1.0F);
        }
    }
}
