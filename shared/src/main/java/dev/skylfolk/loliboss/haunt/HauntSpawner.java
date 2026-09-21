package dev.skylfolk.loliboss.haunt;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.BossShadeEntity;
import dev.skylfolk.loliboss.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * 魅影的生成逻辑（需求：在其它存档里生成一个披着 Boss 皮的被动玩家）。
 *
 * <p>触发时机是服务器启动完成（{@code ServerStartedEvent}）——
 * 那时出生点区块已经加载好了，可以直接放实体。
 *
 * <p>每个存档只生成一次，靠 {@link BossHauntState} 里的
 * {@code shadesSpawnedIn} 记录；而这个状态文件在 {@code config/} 下，
 * 与存档无关，所以真的能"跨存档"。
 */
public final class HauntSpawner {

    private HauntSpawner() {
    }

    public static void onServerStarted(MinecraftServer server) {
        if (server == null || !SkyfolkConfig.b(SkyfolkConfig.COMMON.hauntEnabled, true)) {
            return;
        }

        String worldName = server.getWorldData().getLevelName();
        if (!BossHauntState.shouldSpawnShade(worldName)) {
            return;
        }

        ServerLevel overworld = server.overworld();
        if (overworld == null) {
            return;
        }

        BossShadeEntity shade = ModEntities.BOSS_SHADE.get().create(overworld);
        if (shade == null) {
            Skylfolk.LOG.warn("[skylfolk] 无法创建魅影实体，跳过");
            return;
        }

        BlockPos spawn = overworld.getSharedSpawnPos();
        double offsetY = SkyfolkConfig.d(SkyfolkConfig.COMMON.hauntSpawnOffsetY, 1.0D);

        boolean placed = false;
        for (int dy = 0; dy <= 6 && !placed; dy++) {
            double y = spawn.getY() + offsetY + dy;
            shade.moveTo(spawn.getX() + 0.5D, y, spawn.getZ() + 0.5D, 0.0F, 0.0F);
            if (overworld.noCollision(shade, shade.getBoundingBox())) {
                placed = true;
            }
        }

        if (!placed) {
            Skylfolk.LOG.warn("[skylfolk] 出生点 {} 附近找不到合适落脚点，本次不生成魅影", spawn);
            return;
        }

        shade.setPersistenceRequired();
        overworld.addFreshEntity(shade);
        BossHauntState.markShadeSpawned(worldName);
        Skylfolk.LOG.info("[skylfolk] 存档「{}」已生成魅影于 {}", worldName, shade.blockPosition());
    }

    /** 调试用：直接在指定位置生成一只。 */
    public static boolean spawnAt(ServerLevel level, Vec3 pos) {
        BossShadeEntity shade = ModEntities.BOSS_SHADE.get().create(level);
        if (shade == null) {
            return false;
        }
        shade.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        shade.setPersistenceRequired();
        level.addFreshEntity(shade);
        return true;
    }
}
