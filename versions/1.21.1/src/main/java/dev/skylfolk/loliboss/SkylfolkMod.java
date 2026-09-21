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
 * 1.21.1 版本入口（薄版本层）。
 *
 * <p>注册逻辑本体都在 shared 里，这里只负责把总线接上、把配置挂上、把网络载荷注册好。
 */
@Mod(Skylfolk.MODID)
public class SkylfolkMod {

    public SkylfolkMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModEntities.register(modBus);
        ModItems.register(modBus);
        ModTabs.register(modBus);

        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, SkyfolkConfig.SPEC);

        // 网络层已随 BossHudOverlay / 调试棒一起删除，这里不再注册任何网络载荷
        modBus.addListener(this::onCommonSetup);

        MinecraftForge.EVENT_BUS.register(this);

        Skylfolk.LOG.info("[skylfolk] 喜欢萝莉 Boss 模组已加载（Minecraft 1.21.1 / Forge）");
    }

    private void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            SkyfolkData.resetToConfigDefaults();
            Skylfolk.LOG.info("[skylfolk] 规则初始化完成：装备规则 {} 条，方块黑名单 {} 条，圆满伤害白名单 {} 条",
                    SkyfolkData.gearRules().size(),
                    SkyfolkData.blockPolicy().blacklist().size(),
                    dev.skylfolk.loliboss.combat.LegitDamageSet.allowed().size());
            warnIfNotConfiscate();
        });
    }

    /**
     * 老版本配置文件里写的是 {@code action = "UNEQUIP"}，升级后不会自动变成新的默认值。
     */
    private static void warnIfNotConfiscate() {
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
