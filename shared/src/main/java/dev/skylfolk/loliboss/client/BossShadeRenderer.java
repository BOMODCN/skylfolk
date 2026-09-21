package dev.skylfolk.loliboss.client;

import dev.skylfolk.loliboss.entity.BossShadeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * 魅影渲染器 —— 直接复用 Boss 的皮肤贴图。
 */
public class BossShadeRenderer extends HumanoidMobRenderer<BossShadeEntity, BossShadeModel> {

    public BossShadeRenderer(EntityRendererProvider.Context context) {
        super(context, new BossShadeModel(context.bakeLayer(BossShadeModel.LAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(BossShadeEntity entity) {
        return LoliBossRenderer.TEXTURE;
    }
}
