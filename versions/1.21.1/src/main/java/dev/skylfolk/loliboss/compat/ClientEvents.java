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
 * 客户端注册（1.21.1 版）。
 *
 * <p>必须用 {@code value = Dist.CLIENT} 标注，保证专用服务器不会类加载到客户端类。
 *
 * <p>本轮把 BossHudOverlay / 滚轮调档位 / 客户端状态缓存全部删掉了 ——
 * 血条改用原版 {@code ServerBossEvent}（末影龙式），不需要任何自定义客户端渲染；
 * 调试棒也不再存在。**网络层因此整个消失**，1.21.1 移植的最大差异点（PLAN P-04）随之作废。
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
        event.registerEntityRenderer(ModEntities.TRAINING_ROD.get(),
                context -> new ThrownItemRenderer<>(context, 1.0F, true));
    }
}
