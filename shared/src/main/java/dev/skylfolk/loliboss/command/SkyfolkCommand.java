package dev.skylfolk.loliboss.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.data.SkyfolkData;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.gear.GearGuard;
import dev.skylfolk.loliboss.punish.CommandPunisher;
import dev.skylfolk.loliboss.registry.ModEntities;
import dev.skylfolk.loliboss.util.Feedback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * {@code /skylfolk} 指令树（PLAN §16.1）。
 *
 * <p>子命令：{@code summon} / {@code state} / {@code gear} / {@code rules} /
 * {@code selftest} / {@code punish}。
 */
public final class SkyfolkCommand {

    private SkyfolkCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        var root = Commands.literal("skylfolk")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("summon")
                        .executes(ctx -> summon(ctx.getSource())))
                .then(Commands.literal("state")
                        .executes(ctx -> state(ctx.getSource())))
                .then(Commands.literal("gear")
                        .executes(ctx -> gear(ctx.getSource())))
                .then(Commands.literal("rules")
                        .executes(ctx -> rules(ctx.getSource())))
                .then(Commands.literal("selftest")
                        .executes(ctx -> SelfTest.run(ctx.getSource())))
                .then(Commands.literal("punish")
                        .requires(source -> source.hasPermission(4))
                        .then(Commands.argument("times", IntegerArgumentType.integer(1, 10))
                                .executes(ctx -> punish(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "times")))));
        // 11 个调试能力（原调试棒的功能）挂在 /skylfolk debug 下
        DebugCommand.register(dispatcher, root);
        dispatcher.register(root);
    }

    // =====================================================================

    private static int summon(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Vec3 pos = source.getPosition();
        LoliBossEntity boss = ModEntities.LOLI_BOSS.get().create(level);
        if (boss == null) {
            source.sendFailure(Component.literal("§c[skylfolk] 无法创建 Boss 实体"));
            return 0;
        }
        boss.moveTo(pos.x, pos.y, pos.z, source.getEntity() == null ? 0.0F : source.getEntity().getYRot(), 0.0F);
        boss.setCustomName(Component.literal("\u559c\u6b22\u841d\u8389"));
        boss.setCustomNameVisible(true);
        boss.setHealth(boss.getMaxHealth());
        boss.setPersistenceRequired();
        level.addFreshEntity(boss);
        Feedback.awaken(boss);
        source.sendSuccess(() -> Component.literal("§a[skylfolk] 已召唤「喜欢萝莉」于 "
                + boss.blockPosition().toShortString()), true);
        return 1;
    }

    private static int state(CommandSourceStack source) {
        var bosses = LoliBossEntity.loaded();
        if (bosses.isEmpty()) {
            source.sendSuccess(() -> Component.literal("§7[skylfolk] 当前没有已加载的 Boss"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.literal("§b[skylfolk] 已加载 Boss：" + bosses.size() + " 个"), false);
        for (LoliBossEntity boss : bosses) {
            source.sendSuccess(() -> Component.literal(String.format(
                    "§7- §f%s §7@ %s §7血量 §f%.1f/%.1f §7阶段 §f%s §7卡住 §f%d",
                    boss.getUUID().toString().substring(0, 8),
                    boss.blockPosition().toShortString(),
                    boss.getHealth(), boss.getMaxHealth(),
                    boss.getBossPhase(), boss.getStuckTicks())), false);
            Entity target = boss.getTarget();
            source.sendSuccess(() -> Component.literal("§7  目标：§f"
                    + (target == null ? "无" : target.getName().getString())
                    + "§7  速度 §f" + String.format("%.3f", boss.getFlightSpeed())
                    + "§7  惩罚冷却 §f" + CommandPunisher.cooldownLeft() + "t"), false);
        }
        return bosses.size();
    }

    private static int gear(CommandSourceStack source) {
        var rules = SkyfolkData.gearRules();
        source.sendSuccess(() -> Component.literal(String.format(
                "§b[skylfolk] 装备规则 %d 条；非原版检测 §f%s§b（仅战斗装备 §f%s§b）；攻击力阈值 §f%.1f",
                rules.size(), rules.nonVanillaEnabled() ? "开" : "关",
                rules.nonVanillaWeaponsOnly() ? "是" : "否",
                rules.attackDamageThreshold())), false);
        source.sendSuccess(() -> Component.literal("§7非原版白名单：§f"
                + String.join(", ", rules.nonVanillaWhitelist())), false);
        source.sendSuccess(() -> Component.literal("§7处理方式：§f"
                + dev.skylfolk.loliboss.gear.GearStripAction.current()
                + "§7（CONFISCATE = 收缴到 Boss 身上，击杀后掉落）"
                + "  储物栏槽位 §f"
                + SkyfolkConfig.i(SkyfolkConfig.COMMON.stashSlots, 54)), false);

        if (source.getEntity() instanceof ServerPlayer player) {
            var violation = GearGuard.find(player);
            source.sendSuccess(() -> Component.literal(violation == null
                    ? "§a你当前没有违规装备"
                    : "§c你身上有违规装备：§f" + violation.stack().getHoverName().getString()
                      + "§c（规则：" + violation.rule().describe() + "）"), false);
        }
        return rules.size();
    }

    private static int rules(CommandSourceStack source) {
        var policy = SkyfolkData.blockPolicy();
        source.sendSuccess(() -> Component.literal(String.format(
                "§b[skylfolk] 可破坏方块：黑名单 §f%d§b 条，硬度上限 §f%.1f§b，允许方块实体 §f%s",
                policy.blacklist().size(),
                SkyfolkConfig.d(SkyfolkConfig.COMMON.breakMaxHardness, 10.0D),
                policy.allows(source.getLevel(), BlockPos.containing(source.getPosition())))), false);
        source.sendSuccess(() -> Component.literal("§7移动：挖方块间隔 §f"
                + SkyfolkConfig.i(SkyfolkConfig.COMMON.breakIntervalTicks, 40) + "t§7，穿墙距离 §f"
                + SkyfolkConfig.d(SkyfolkConfig.COMMON.phaseDistance, 8.0D) + "§7 格，厚度上限 §f"
                + SkyfolkConfig.i(SkyfolkConfig.COMMON.phaseMaxThickness, 3) + "§7 格"), false);
        return 1;
    }

    /** 立刻对执行者触发一次指令惩罚 —— 用来验证 R-19 / R-20 / R-21。 */
    private static int punish(CommandSourceStack source, int times) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("§c[skylfolk] 该指令必须由玩家执行"));
            return 0;
        }
        LoliBossEntity boss = LoliBossEntity.loaded().stream().findFirst().orElse(null);
        if (boss == null) {
            ServerLevel level = source.getLevel();
            boss = ModEntities.LOLI_BOSS.get().create(level);
            if (boss == null) {
                return 0;
            }
            Vec3 pos = source.getPosition();
            boss.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
            level.addFreshEntity(boss);
        }
        Skylfolk.LOG.warn("[skylfolk] /skylfolk punish 被 {} 手动触发 {} 次",
                player.getGameProfile().getName(), times);
        for (int i = 0; i < times; i++) {
            CommandPunisher.forceExecute(boss, player);
        }
        return times;
    }
}
