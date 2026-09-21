package dev.skylfolk.loliboss.client;

import dev.skylfolk.loliboss.compat.Compat;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * Boss 渲染器（需求 R-02 / R-03）。
 *
 * <p>用 {@link HumanoidMobRenderer} 可以直接白拿头部装饰层、手持物层与鞘翅层，
 * 阴影半径 0.5 与僵尸一致。
 */
public class LoliBossRenderer extends HumanoidMobRenderer<LoliBossEntity, LoliBossModel> {

    public static final ResourceLocation TEXTURE = Compat.id("textures/entity/loli_boss.png");

    public LoliBossRenderer(EntityRendererProvider.Context context) {
        super(context, new LoliBossModel(context.bakeLayer(LoliBossModel.LAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(LoliBossEntity entity) {
        return TEXTURE;
    }
}
