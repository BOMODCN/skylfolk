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
import net.minecraft.world.item.NameTagItem;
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
import net.minecraftforge.server.ServerLifecycleHooks;

/**
 * 游戏总线事件（1.21.1 版）。
 *
 * <p>与 1.20.1 版唯一的差别是 tick 事件：
 * 1.20.1 是 {@code TickEvent.ServerTickEvent} + {@code event.phase}，
 * 1.21.1 拆成了 {@code TickEvent.ServerTickEvent.Post}。
 *
 * <p>{@code MinecraftServer} 的获取刻意走
 * {@link ServerLifecycleHooks#getCurrentServer()}，绕开
 * "Post 是 record（server()）还是 class（getServer()）"的分歧。
 */
@Mod.EventBusSubscriber(modid = Skylfolk.MODID)
public final class ForgeEvents {

    private static int nameScanCounter;

    private ForgeEvents() {
    }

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
        if (event.getEntity() instanceof LoliBossEntity) {
            dev.skylfolk.loliboss.haunt.BossHauntState.markHaunted();
            return;
        }
        if (!(event.getEntity() instanceof Zombie zombie)) {
            return;
        }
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
        server.execute(() -> BossConverter.tryConvert(zombie));
    }

    // =====================================================================
    //  每 tick
    // =====================================================================

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent.Post event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }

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
