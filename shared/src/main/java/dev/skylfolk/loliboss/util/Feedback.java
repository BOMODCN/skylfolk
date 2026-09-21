package dev.skylfolk.loliboss.util;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 统一的视听反馈。
 *
 * <h2>⚠️ 本类<b>刻意不含任何声音</b></h2>
 *
 * <p>需求明确要求 Boss「没有声音」。而 {@code Entity#isSilent()} 只静音<b>实体自身</b>
 * 发出的声音 —— 像下面这样直接调 {@code level.playSound(...)} 播出来的声音
 * <b>不受它影响</b>，会照响不误。
 *
 * <p>所以这里把原先的 6 处 {@code playSound} 全部删掉了，只保留粒子与文字反馈。
 * <b>以后往本类加反馈时，请不要再引入 {@code playSound}。</b>
 */
public final class Feedback {

    private Feedback() {
    }

    private static void fx(Level level, double x, double y, double z, ParticleOptions particle,
                           int count, double spread, double speed) {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(particle, x, y, z, count, spread, spread, spread, speed);
        }
    }

    /** 免伤反馈：附魔光点（无音效）。 */
    public static void immune(LivingEntity boss) {
        fx(boss.level(), boss.getX(), boss.getEyeY() - 0.2D, boss.getZ(),
                ParticleTypes.ENCHANTED_HIT, 8, 0.35D, 0.02D);
    }

    /** 伤害被钳制到上限时的反馈（仅在关掉 invulnerable 的调试模式下会用到）。 */
    public static void capped(LivingEntity boss) {
        fx(boss.level(), boss.getX(), boss.getEyeY() - 0.4D, boss.getZ(),
                ParticleTypes.CRIT, 6, 0.3D, 0.05D);
    }

    /** 500 点暴击的反馈（无音效）。 */
    public static void crit(LivingEntity boss, Entity target) {
        fx(target.level(), target.getX(), target.getY() + 1.0D, target.getZ(),
                ParticleTypes.EXPLOSION, 1, 0.0D, 0.0D);
    }

    /** 暴击前摇：给玩家 0.4 秒反应时间（无音效）。 */
    public static void critCharge(LivingEntity boss) {
        fx(boss.level(), boss.getX(), boss.getEyeY(), boss.getZ(),
                ParticleTypes.SOUL_FIRE_FLAME, 12, 0.4D, 0.01D);
    }

    /** Boss 觉醒（命名牌转化成功，无音效）。 */
    public static void awaken(LivingEntity boss) {
        fx(boss.level(), boss.getX(), boss.getY() + 1.2D, boss.getZ(),
                ParticleTypes.SOUL_FIRE_FLAME, 40, 0.6D, 0.04D);
    }

    /** 检测到违规装备（无音效）。 */
    public static void gearDetected(LivingEntity boss, LivingEntity player) {
        fx(player.level(), player.getX(), player.getEyeY(), player.getZ(),
                ParticleTypes.CRIT, 20, 0.5D, 0.1D);
    }

    /** 穿墙前摇（无音效）。 */
    public static void phaseCharge(LivingEntity boss) {
        double midY = boss.getY() + boss.getBbHeight() * 0.5D;
        fx(boss.level(), boss.getX(), midY, boss.getZ(), ParticleTypes.PORTAL, 25, 0.5D, 0.4D);
    }

    /** 穿墙落点（无音效）。 */
    public static void phaseBurst(LivingEntity boss) {
        double midY = boss.getY() + boss.getBbHeight() * 0.5D;
        fx(boss.level(), boss.getX(), midY, boss.getZ(), ParticleTypes.REVERSE_PORTAL, 30, 0.4D, 0.5D);
    }

    /** 挖掉一个方块（无音效）。 */
    public static void blockBroken(Level level, BlockPos pos) {
        fx(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                ParticleTypes.CLOUD, 8, 0.3D, 0.02D);
    }

    /** 被调教棒击败时的华丽收场（无音效）。 */
    public static void defeated(LivingEntity boss) {
        fx(boss.level(), boss.getX(), boss.getY() + 1.0D, boss.getZ(),
                ParticleTypes.EXPLOSION_EMITTER, 1, 0.0D, 0.0D);
        fx(boss.level(), boss.getX(), boss.getY() + 1.0D, boss.getZ(),
                ParticleTypes.SOUL_FIRE_FLAME, 60, 1.0D, 0.06D);
    }

    /** 15 分钟保护期结束、当场回满血（无音效）。 */
    public static void protectionEnded(LivingEntity boss) {
        double y = boss.getY() + boss.getBbHeight() * 0.5D;
        fx(boss.level(), boss.getX(), y, boss.getZ(), ParticleTypes.TOTEM_OF_UNDYING, 80, 0.8D, 0.5D);
        fx(boss.level(), boss.getX(), y, boss.getZ(), ParticleTypes.FLASH, 1, 0.0D, 0.0D);
        fx(boss.level(), boss.getX(), y, boss.getZ(), ParticleTypes.END_ROD, 50, 1.0D, 0.15D);
    }

    /** 低血指令惩罚的前摇警告（无音效）。 */
    public static void punishWarning(LivingEntity boss, ServerPlayer victim) {
        fx(victim.level(), victim.getX(), victim.getEyeY(), victim.getZ(),
                ParticleTypes.SOUL, 30, 0.6D, 0.02D);
        victim.displayClientMessage(Component.translatable("msg.skylfolk.punish_warning"), true);
        title(victim,
                Component.translatable("msg.skylfolk.punish_title"),
                Component.translatable("msg.skylfolk.punish_subtitle"));
    }

    /** 给单个玩家发标题。 */
    public static void title(ServerPlayer player, Component title, Component subtitle) {
        try {
            player.connection.send(new ClientboundSetTitlesAnimationPacket(4, 40, 12));
            player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
            player.connection.send(new ClientboundSetTitleTextPacket(title));
        } catch (RuntimeException ignored) {
            // 标题只是锦上添花，失败就算了
        }
    }

    /** 沿路径节点画粒子（调试指令 path 用）。 */
    public static void pathParticles(Level level, List<Vec3> points) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        for (Vec3 point : points) {
            serverLevel.sendParticles(ParticleTypes.END_ROD,
                    point.x, point.y, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }
}
