package dev.skylfolk.loliboss.compat;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.command.SkyfolkCommand;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.BossShadeEntity;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.gear.GearGuard;
import dev.skylfolk.loliboss.punish.CommandPunisher;
import dev.skylfolk.loliboss.registry.ModEntities;
import dev.skylfolk.loliboss.summon.BossConverter;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.world.item.NameTagItem;

/**
 * 游戏总线事件（1.20.1 版）。
 *
 * <h2>关于那两个 {@code EventPriority.LOWEST} 的死亡/攻击拦截</h2>
 *
 * <p>这是「不死之身」的<b>兜底层</b>。主防线是 {@link LoliBossEntity} 里对
 * {@code setHealth} / {@code die} / {@code remove} 的方法覆写 —— 那一层不依赖任何事件，无法被绕过。
 *
 * <p>之所以用 {@code LOWEST}：调研「氪金萝莉」源码发现，它在
 * {@code EventUtil} 里同样以 {@code EventPriority.LOWEST} 执行
 * {@code event.setCanceled(false)}，<b>专门用来反向覆盖其它模组的死亡保护</b>。
 * 用同一优先级至少能和它站在同一起跑线上；真正可靠的是方法覆写那一层。
 */
@Mod.EventBusSubscriber(modid = Skylfolk.MODID)
public final class ForgeEvents {

    private static int nameScanCounter;

    private ForgeEvents() {
    }

    // =====================================================================
    //  MOD 总线
    // =====================================================================

    @Mod.EventBusSubscriber(modid = Skylfolk.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {

        @SubscribeEvent
        public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
            event.put(ModEntities.LOLI_BOSS.get(), LoliBossEntity.createAttributes().build());
            event.put(ModEntities.BOSS_SHADE.get(), BossShadeEntity.createAttributes().build());
        }

        private ModBus() {
        }
    }

    // =====================================================================
    //  不死之身：兜底层
    // =====================================================================

    /** 未经授权的攻击一律取消。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof LoliBossEntity boss)) {
            return;
        }
        if (!boss.isDebugKillAuthorized()
                && SkyfolkConfig.b(SkyfolkConfig.COMMON.invulnerable, true)) {
            event.setCanceled(true);
        }
    }

    /**
     * 未经授权的死亡一律取消<b>并回满血</b>。
     *
     * <p>只 {@code setCanceled(true)} 是不够的 —— 血量和死亡状态可能已经被改掉了，
     * 必须同时把血量写回去，才能真正"复活"。
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof LoliBossEntity boss)) {
            return;
        }
        if (!boss.isDebugKillAuthorized()
                && SkyfolkConfig.b(SkyfolkConfig.COMMON.invulnerable, true)) {
            event.setCanceled(true);
            boss.setHealth(boss.getMaxHealth());
        }
    }

    // =====================================================================
    //  数据包 / 指令注册
    // =====================================================================

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(SkyfolkReloadListener.get());
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        SkyfolkCommand.register(event.getDispatcher());
    }

    /** 服务器启动完成 → 检查是否需要在这个存档里生成魅影（跨存档机制）。 */
    @SubscribeEvent
    public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
        dev.skylfolk.loliboss.haunt.HauntSpawner.onServerStarted(event.getServer());
    }

    // =====================================================================
    //  命名牌召唤
    // =====================================================================

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        // Boss 一旦出现在世界里，就记下"已被召唤" —— 之后进入其它存档时会生成魅影
        if (event.getEntity() instanceof LoliBossEntity) {
            dev.skylfolk.loliboss.haunt.BossHauntState.markHaunted();
            return;
        }
        if (!(event.getEntity() instanceof Zombie zombie)) {
            return;
        }
        // 大整合包里夜间会自然生成成百上千只僵尸，没有自定义名的永远不可能是 Boss
        if (zombie.getCustomName() == null) {
            return;
        }
        MinecraftServer server = event.getLevel().getServer();
        if (server == null) {
            return;
        }
        server.execute(() -> BossConverter.tryConvert(zombie));
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Zombie zombie)) {
            return;
        }
        if (!(event.getItemStack().getItem() instanceof NameTagItem)) {
            return;
        }
        MinecraftServer server = event.getEntity().getServer();
        if (server == null) {
            return;
        }
        // NameTagItem 会在本事件「之后」才写入自定义名，所以必须延后 1 tick 判定
        server.execute(() -> BossConverter.tryConvert(zombie));
    }

    // =====================================================================
    //  每 tick：装备扫描 + 指令惩罚 + 命名牌兜底扫描
    // =====================================================================

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();

        GearGuard.tick(server);
        CommandPunisher.tick(server);

        int scanInterval = Math.max(1, SkyfolkConfig.i(SkyfolkConfig.COMMON.scanIntervalTicks, 20));
        if (++nameScanCounter >= scanInterval) {
            nameScanCounter = 0;
            nameScanFallback(server);
        }
    }

    private static void nameScanFallback(MinecraftServer server) {
        double radius = SkyfolkConfig.d(SkyfolkConfig.COMMON.convertRadiusBlocks, 64.0D);
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer player : level.players()) {
                List<Zombie> nearby = level.getEntitiesOfClass(Zombie.class,
                        player.getBoundingBox().inflate(radius),
                        zombie -> zombie.getCustomName() != null);
                for (Zombie zombie : nearby) {
                    BossConverter.tryConvert(zombie);
                }
            }
        }
    }
}
