package dev.skylfolk.loliboss.util;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 体素射线与落点判定工具，供穿墙瞬移 / 挖方块 / 反困共用（需求 R-07 / R-09 / R-26）。
 */
public final class PathUtil {

    /** 采样步长（格）。0.25 足够细，又不至于把服务器算爆。 */
    private static final double STEP = 0.25D;

    private PathUtil() {
    }

    public static boolean isSolid(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        return !state.getCollisionShape(level, pos).isEmpty();
    }

    /**
     * 沿 from→to 采样，返回第一个阻挡视线的实心方块。
     *
     * @param maxDistance 最大检测距离（格）
     */
    @Nullable
    public static BlockPos firstBlockingBlock(Level level, Vec3 from, Vec3 to, double maxDistance) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 1.0E-4D) {
            return null;
        }
        Vec3 dir = delta.scale(1.0D / length);
        double limit = Math.min(length, maxDistance);
        for (double t = 0.5D; t <= limit; t += STEP) {
            BlockPos pos = BlockPos.containing(from.add(dir.scale(t)));
            if (isSolid(level, pos)) {
                return pos;
            }
        }
        return null;
    }

    /**
     * from→to 路径上"最长的一段连续实体方块"的厚度（格）。
     *
     * <p>用来判断这堵墙能不能直接穿过去。
     */
    public static int maxSolidRun(Level level, Vec3 from, Vec3 to) {
        Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 1.0E-4D) {
            return 0;
        }
        Vec3 dir = delta.scale(1.0D / length);
        int run = 0;
        int maxRun = 0;
        for (double t = 0.0D; t <= length; t += STEP) {
            BlockPos pos = BlockPos.containing(from.add(dir.scale(t)));
            if (isSolid(level, pos)) {
                run++;
                maxRun = Math.max(maxRun, run);
            } else {
                run = 0;
            }
        }
        return (int) Math.ceil(maxRun * STEP);
    }

    /** 该位置能否安全站下这个实体。 */
    public static boolean isFree(Level level, Entity entity, Vec3 wanted) {
        AABB box = entity.getBoundingBox().move(wanted.subtract(entity.position()));
        return level.noCollision(entity, box);
    }

    /**
     * 从 {@code wanted} 出发，沿"目标方向"回退，找到第一个能容纳实体的落点。
     *
     * @return 安全落点；找不到返回 null
     */
    @Nullable
    public static Vec3 findSafeSpot(Level level, Entity entity, Vec3 wanted, Vec3 approachFrom) {
        if (isFree(level, entity, wanted)) {
            return wanted;
        }
        Vec3 delta = wanted.subtract(approachFrom);
        double length = delta.length();
        if (length < 1.0E-4D) {
            return null;
        }
        Vec3 dir = delta.scale(1.0D / length);
        for (double back = 0.5D; back <= length; back += 0.5D) {
            Vec3 candidate = wanted.subtract(dir.scale(back));
            if (isFree(level, entity, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    /** 实体当前是否卡在方块里。 */
    public static boolean isInsideBlocks(Level level, Entity entity) {
        return !level.noCollision(entity, entity.getBoundingBox().deflate(1.0E-3D));
    }
}
