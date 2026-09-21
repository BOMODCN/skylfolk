package dev.skylfolk.loliboss;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.data.SkyfolkData;
import dev.skylfolk.loliboss.registry.ModEntities;
import dev.skylfolk.loliboss.registry.ModItems;
import dev.skylfolk.loliboss.registry.ModTabs;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/**
 * 1.20.1 版本入口（薄版本层）。
 *
 * <p>注册逻辑本体都在 shared 里，这里只负责把总线接上、把配置挂上、把网络包注册好。
 */
@Mod(Skylfolk.MODID)
public class SkylfolkMod {

    public SkylfolkMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModEntities.register(modBus);
        ModItems.register(modBus);
        ModTabs.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SkyfolkConfig.SPEC);

        modBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.register(this);

        Skylfolk.LOG.info("[skylfolk] 喜欢萝莉 Boss 模组已加载（Minecraft 1.20.1 / Forge）");
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            // 配置此刻已可用，先把规则刷成配置默认值；
            // 数据包（含模组内置的那三份）会在服务器资源重载时覆盖上来。
            SkyfolkData.resetToConfigDefaults();
            Skylfolk.LOG.info("[skylfolk] 规则初始化完成：装备规则 {} 条，方块黑名单 {} 条，圆满伤害白名单 {} 条",
                    SkyfolkData.gearRules().size(),
                    SkyfolkData.blockPolicy().blacklist().size(),
                    dev.skylfolk.loliboss.combat.LegitDamageSet.allowed().size());
            logKeySettings();
        });
    }

    /** 启动时把关键设定打出来，方便一眼确认行为是否符合预期。 */
    private static void logKeySettings() {
        var cfg = SkyfolkConfig.COMMON;
        Skylfolk.LOG.info("[skylfolk] Boss 免疫一切伤害 = {}（唯一击杀方式：调教棒）",
                SkyfolkConfig.b(cfg.invulnerable, true));
        Skylfolk.LOG.info("[skylfolk] 末影龙式血条 = {}，颜色 = {}",
                SkyfolkConfig.b(cfg.bossBarEnabled, true),
                SkyfolkConfig.e(cfg.bossBarColor, net.minecraft.world.BossEvent.BossBarColor.PINK));
        Skylfolk.LOG.info("[skylfolk] 攻击间隔 = {} tick", SkyfolkConfig.i(cfg.attackIntervalTicks, 5));
        Skylfolk.LOG.info("[skylfolk] 保护期 = {} tick（{} 分钟）；调教棒无视保护期 = {}",
                SkyfolkConfig.i(cfg.protectionTicks, 18000),
                SkyfolkConfig.i(cfg.protectionTicks, 18000) / 1200,
                SkyfolkConfig.b(cfg.rodIgnoresProtection, true));
        Skylfolk.LOG.info("[skylfolk] 原版武器倍率 = {}（约 {}% 减伤），空手每击 = {}，单次上限 = {}",
                SkyfolkConfig.d(cfg.vanillaWeaponMultiplier, 0.047D),
                Math.round((1.0D - SkyfolkConfig.d(cfg.vanillaWeaponMultiplier, 0.047D)) * 100.0D),
                SkyfolkConfig.d(cfg.bareHandDamage, 0.05D),
                SkyfolkConfig.d(cfg.perHitDamageCap, 20.0D));
        Skylfolk.LOG.info("[skylfolk] 调教棒：启用 = {}，需要 OP = {}",
                SkyfolkConfig.b(cfg.rodEnabled, true),
                SkyfolkConfig.b(cfg.rodRequiresOp, false));
        if (SkyfolkConfig.b(cfg.rodRequiresOp, false)) {
            Skylfolk.LOG.warn("""
                    [skylfolk] 调教棒当前被设置为"需要管理员权限"。
                    如果你希望任何人都能直接使用，请把 config/skylfolk-common.toml 里
                    [training_rod] 的 requiresOp 改成 false，或删掉该配置文件让它重新生成。""");
        }

        dev.skylfolk.loliboss.gear.GearStripAction action =
                dev.skylfolk.loliboss.gear.GearStripAction.current();
        if (action == dev.skylfolk.loliboss.gear.GearStripAction.CONFISCATE) {
            Skylfolk.LOG.info("[skylfolk] 违规装备处理方式：CONFISCATE（收缴到 Boss 身上，击杀后统一掉落）");
        } else {
            Skylfolk.LOG.warn("""
                    [skylfolk] 违规装备处理方式是 {}，不会收缴到 Boss 身上。
                    想要「Boss 没收装备、死后统一掉落」的效果，请把 config/skylfolk-common.toml 里
                    [gear_guard] 的 action 改成 CONFISCATE，或删掉该配置文件让它重新生成。""", action);
        }
    }
}
