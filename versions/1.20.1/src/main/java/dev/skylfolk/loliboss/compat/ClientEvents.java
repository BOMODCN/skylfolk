package dev.skylfolk.loliboss.compat;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.client.LoliBossModel;
import dev.skylfolk.loliboss.client.LoliBossRenderer;
import dev.skylfolk.loliboss.registry.ModEntities;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 客户端注册（1.20.1 版）。
 *
 * <p>必须用 {@code value = Dist.CLIENT} 标注：这样专用服务器永远不会类加载到
 * 这个类，也就不会因为引用 {@code HumanoidModel} 等客户端类而崩溃。
 */
@Mod.EventBusSubscriber(modid = Skylfolk.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientEvents {

    private ClientEvents() {
    }

    @SubscribeEvent
    public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LoliBossModel.LAYER, LoliBossModel::createBodyLayer);
        event.registerLayerDefinition(dev.skylfolk.loliboss.client.BossShadeModel.LAYER,
                dev.skylfolk.loliboss.client.BossShadeModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.LOLI_BOSS.get(), LoliBossRenderer::new);
        event.registerEntityRenderer(ModEntities.BOSS_SHADE.get(),
                dev.skylfolk.loliboss.client.BossShadeRenderer::new);
        // 调教棒投射物：直接按物品形态渲染（末地烛）
        event.registerEntityRenderer(ModEntities.TRAINING_ROD.get(),
                context -> new ThrownItemRenderer<>(context, 1.0F, true));
    }
}
