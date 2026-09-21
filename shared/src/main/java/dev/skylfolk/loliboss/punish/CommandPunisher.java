package dev.skylfolk.loliboss.punish;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.util.Feedback;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 低血量指令惩罚（需求 R-19 / R-20 / R-21）。
 *
 * <p>Boss 血量低于阈值时，每次受击有极小概率触发；触发后先给
 * {@code telegraphTicks} 的前摇警告（标题 + 灵魂粒子 + 音效），
 * 让玩家明白这是模组机制而不是服务器抽风，然后以<b>权限等级 4</b>执行：
 * <ul>
 *   <li>{@code clear <player>} —— 清空背包（R-21）</li>
 *   <li>{@code kick <player> <reason>} —— 强行踢出服务器（R-20）</li>
 *   <li>配置里的附加指令模板（{@code %player%} 占位符）</li>
 * </ul>
 *
 * <p>安全设计：所有指令都来自服务端配置文件，由服主掌控；每次执行写 WARN 日志；
 * 提供 {@code punishExempt} 玩家白名单与全局冷却。
 */
public final class CommandPunisher {

    private static final class Pending {
        private final ServerPlayer victim;
        private final LoliBossEntity boss;
        private int ticksLeft;

        private Pending(ServerPlayer victim, LoliBossEntity boss, int ticksLeft) {
            this.victim = victim;
            this.boss = boss;
            this.ticksLeft = ticksLeft;
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<UUID, Integer> IMMUNITY = new HashMap<>();

    private static int globalCooldown;
    private static int enragedTickCounter;

    private CommandPunisher() {
    }

    private static boolean enabled() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.enableMod, true)
                && SkyfolkConfig.b(SkyfolkConfig.COMMON.punishEnabled, true);
    }

    private static boolean exempt(ServerPlayer player) {
        String name = player.getGameProfile().getName();
        for (String entry : SkyfolkConfig.list(SkyfolkConfig.COMMON.punishExempt, List.of())) {
            if (entry.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    // =====================================================================
    //  触发
    // =====================================================================

    /** Boss 每次受击后调用（免疫模式下则是"每次被攻击"后调用）。 */
    public static void onBossDamaged(LoliBossEntity boss, DamageSource source) {
        if (!enabled() || globalCooldown > 0 || !PENDING.isEmpty()) {
            return;
        }
        // 免疫模式下 Boss 血量恒满，狂暴判定改为"始终视为狂暴"
        if (!boss.isAlwaysEnraged()
                && boss.getHealth() >= SkyfolkConfig.d(SkyfolkConfig.COMMON.punishLowHealthThreshold, 50.0D)) {
            return;
        }
        Entity attacker = source.getEntity();
        if (!(attacker instanceof ServerPlayer player)) {
            return;
        }
        if (exempt(player) || immunityLeft(player) > 0) {
            return;
        }
        float chance = SkyfolkConfig.f(SkyfolkConfig.COMMON.punishChancePerHit, 0.002F);
        if (chance > 0.0F && boss.getRandom().nextFloat() < chance) {
            schedule(boss, player);
        }
    }

    /** 狂暴阶段每秒调用一次（由 Boss 的 tick 驱动）。 */
    public static void onEnragedSecond(LoliBossEntity boss) {
        if (!enabled() || globalCooldown > 0 || !PENDING.isEmpty()) {
            return;
        }
        if (!boss.isAlwaysEnraged()
                && boss.getHealth() >= SkyfolkConfig.d(SkyfolkConfig.COMMON.punishLowHealthThreshold, 50.0D)) {
            return;
        }
        if (!(boss.getTarget() instanceof ServerPlayer player)) {
            return;
        }
        if (exempt(player) || immunityLeft(player) > 0) {
            return;
        }
        float chance = SkyfolkConfig.f(SkyfolkConfig.COMMON.punishChancePerSecond, 0.0005F);
        if (chance > 0.0F && boss.getRandom().nextFloat() < chance) {
            schedule(boss, player);
        }
    }

    private static int immunityLeft(ServerPlayer player) {
        return IMMUNITY.getOrDefault(player.getUUID(), 0);
    }

    private static void schedule(LoliBossEntity boss, ServerPlayer player) {
        int telegraph = SkyfolkConfig.i(SkyfolkConfig.COMMON.punishTelegraphTicks, 30);
        boss.tauntPunish();
        Feedback.punishWarning(boss, player);
        if (telegraph <= 0) {
            execute(new Pending(player, boss, 0));
            return;
        }
        PENDING.add(new Pending(player, boss, telegraph));
    }

    // =====================================================================
    //  每 tick 驱动
    // =====================================================================

    public static void tick(MinecraftServer server) {
        if (globalCooldown > 0) {
            --globalCooldown;
        }
        if (!IMMUNITY.isEmpty()) {
            IMMUNITY.replaceAll((key, value) -> value - 1);
            IMMUNITY.values().removeIf(value -> value <= 0);
        }
        if (++enragedTickCounter >= 20) {
            enragedTickCounter = 0;
            if (enabled()) {
                for (LoliBossEntity boss : LoliBossEntity.loaded()) {
                    if (boss.isAlive()) {
                        onEnragedSecond(boss);
                    }
                }
            }
        }

        if (PENDING.isEmpty()) {
            return;
        }
        for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
            Pending pending = it.next();
            if (--pending.ticksLeft > 0) {
                continue;
            }
            it.remove();
            execute(pending);
        }
    }

    // =====================================================================
    //  执行
    // =====================================================================

    private static void execute(Pending pending) {
        ServerPlayer victim = pending.victim;
        MinecraftServer server = victim.getServer();
        if (server == null || victim.hasDisconnected()) {
            return;
        }

        CommandSourceStack root = server.createCommandSourceStack()
                .withPermission(4)
                .withSuppressedOutput();
        String name = victim.getGameProfile().getName();
        boolean ran = false;

        // 先清包再踢人 —— 顺序反过来的话 clear 会因为玩家已离线而失败
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.punishClearInventory, true)) {
            server.getCommands().performPrefixedCommand(root, "clear " + name);
            ran = true;
        }
        for (String template : SkyfolkConfig.list(SkyfolkConfig.COMMON.punishExtraCommands, List.of())) {
            if (template == null || template.isBlank()) {
                continue;
            }
            server.getCommands().performPrefixedCommand(root, template.replace("%player%", name));
            ran = true;
        }
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.punishKick, true)) {
            String reason = SkyfolkConfig.s(SkyfolkConfig.COMMON.punishKickReason,
                    "\u88ab\u300c\u559c\u6b22\u841d\u8389\u300d\u653e\u9010\u4e86");
            server.getCommands().performPrefixedCommand(root, "kick " + name + " " + reason);
            ran = true;
        }

        globalCooldown = SkyfolkConfig.i(SkyfolkConfig.COMMON.punishCooldownTicks, 1200);
        IMMUNITY.put(victim.getUUID(),
                SkyfolkConfig.i(SkyfolkConfig.COMMON.punishPerPlayerImmunityTicks, 600));

        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.logPunish, true)) {
            Skylfolk.LOG.warn("[skylfolk] 指令惩罚已对 {} 执行（Boss {}，实际执行={}）",
                    name, pending.boss.getUUID(), ran);
        }
    }

    /** 调试棒 / 自检用：立刻对指定玩家执行一次惩罚。 */
    public static void forceExecute(LoliBossEntity boss, ServerPlayer player) {
        execute(new Pending(player, boss, 0));
    }

    @Nullable
    public static ServerPlayer currentTargetOf(LoliBossEntity boss) {
        return boss.getTarget() instanceof ServerPlayer player ? player : null;
    }

    /** 供自检报告使用。 */
    public static int pendingCount() {
        return PENDING.size();
    }

    public static int cooldownLeft() {
        return globalCooldown;
    }
}
