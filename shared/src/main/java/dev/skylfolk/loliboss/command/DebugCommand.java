package dev.skylfolk.loliboss.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.skylfolk.loliboss.data.SkyfolkData;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.util.Feedback;
import dev.skylfolk.loliboss.util.PathUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * {@code /skylfolk debug ...} —— 原先「调试棒」的 11 个能力，整体搬到这里。
 *
 * <p>之所以搬走：需求要求调教棒<b>只有一个功能</b>（击败 Boss）。
 * 但排查问题时这些工具又必不可少，所以做成指令（权限等级 2），两全其美。
 *
 * <p>原生支持服务端控制台调用（Boss 高亮、NBT 打印这类会以聊天栏文字返回）。
 */
public final class DebugCommand {

    private DebugCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher,
                                com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("debug")
                .then(Commands.literal("inspect")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> inspect(ctx.getSource(), target(ctx)))))
                .then(Commands.literal("target")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> forceTarget(ctx.getSource(), target(ctx)))))
                .then(Commands.literal("ai")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> toggleAi(ctx.getSource(), target(ctx)))))
                .then(Commands.literal("damage")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.0D, 1000000.0D))
                                        .executes(ctx -> damageTest(ctx.getSource(), target(ctx),
                                                DoubleArgumentType.getDouble(ctx, "amount"))))))
                .then(Commands.literal("killtest")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> killTest(ctx.getSource(), target(ctx)))))
                .then(Commands.literal("phase")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> phaseTest(ctx.getSource(), target(ctx)))))
                .then(Commands.literal("path")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> pathDebug(ctx.getSource(), target(ctx)))))
                .then(Commands.literal("nbt")
                        .then(Commands.argument("target", EntityArgument.entity())
                                .executes(ctx -> nbtDump(ctx.getSource(), target(ctx)))))
                .then(Commands.literal("block")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(ctx -> blockInspect(ctx.getSource(),
                                        BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                .then(Commands.literal("taunt")
                        .then(Commands.argument("category",
                                        com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(ctx -> taunt(ctx.getSource(),
                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "category")))))
                .then(Commands.literal("breakblock")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(ctx -> blockBreak(ctx.getSource(),
                                        BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))));
    }

    private static LivingEntity target(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Entity entity = EntityArgument.getEntity(ctx, "target");
        if (!(entity instanceof LivingEntity living)) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.dispatcherParseException()
                    .create("目标不是生物实体");
        }
        return living;
    }

    private static void say(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }

    // =====================================================================
    //  实体检查
    // =====================================================================

    private static int inspect(CommandSourceStack source, LivingEntity target) {
        say(source, "§b=== " + target.getName().getString() + " ===");
        say(source, String.format("§7类型 §f%s§7  实体ID §f%d",
                net.minecraft.world.entity.EntityType.getKey(target.getType()), target.getId()));
        say(source, String.format("§7血量 §f%.1f§7/§f%.1f", target.getHealth(), target.getMaxHealth()));
        say(source, String.format("§7坐标 §f%.2f %.2f %.2f",
                target.getX(), target.getY(), target.getZ()));
        say(source, String.format("§7速度 §f%.3f %.3f %.3f  合速度 §f%.3f",
                target.getDeltaMovement().x, target.getDeltaMovement().y,
                target.getDeltaMovement().z, target.getDeltaMovement().length()));

        for (Attribute attribute : List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED,
                Attributes.ATTACK_DAMAGE, Attributes.FLYING_SPEED, Attributes.FOLLOW_RANGE,
                Attributes.KNOCKBACK_RESISTANCE, Attributes.ARMOR)) {
            AttributeInstance instance = target.getAttribute(attribute);
            if (instance != null) {
                say(source, String.format("§7  %s §f%.4f", attribute.getDescriptionId(), instance.getValue()));
            }
        }

        if (target instanceof Mob mob) {
            say(source, "§7AI §f" + (mob.isNoAi() ? "已禁用" : "启用")
                    + "§7  无重力 §f" + mob.isNoGravity()
                    + "§7  在地面 §f" + mob.onGround()
                    + "§7  静音 §f" + mob.isSilent());
            say(source, "§7目标 §f" + (mob.getTarget() == null ? "无" : mob.getTarget().getName().getString())
                    + "§7  载具 §f" + (mob.getVehicle() == null ? "无" : mob.getVehicle().getName().getString()));
            say(source, "§7Goal §f" + mob.goalSelector.getAvailableGoals().size()
                    + "§7  TargetGoal §f" + mob.targetSelector.getAvailableGoals().size()
                    + "§7  寻路 §f" + (mob.getNavigation().isInProgress() ? "进行中" : "空闲"));
        }

        if (target instanceof LoliBossEntity boss) {
            say(source, "§d[Boss] 阶段 §f" + boss.getBossPhase()
                    + "§d  卡住计数 §f" + boss.getStuckTicks()
                    + "§d  暴击蓄力 §f" + boss.isCritCharging()
                    + "§d  授权击杀 §f" + boss.isDebugKillAuthorized()
                    + "§d  没收装备 §f" + boss.getStashCount() + " 件");
            say(source, String.format("§d[Boss] 飞行速度 §f%.3f §d格/tick（玩家冲刺约 0.28）",
                    boss.getFlightSpeed()));
        }
        return 1;
    }

    // =====================================================================
    //  强制锁定 / AI 开关
    // =====================================================================

    private static int forceTarget(CommandSourceStack source, LivingEntity target) {
        if (!(target instanceof Mob mob)) {
            say(source, "§c该目标不是 Mob");
            return 0;
        }
        if (!(source.getEntity() instanceof LivingEntity owner)) {
            say(source, "§c该指令需要由生物执行（控制台无法被锁定）");
            return 0;
        }
        mob.setTarget(owner);
        say(source, "§e[debug] §f" + mob.getName().getString() + " 已锁定 " + owner.getName().getString());
        return 1;
    }

    private static int toggleAi(CommandSourceStack source, LivingEntity target) {
        if (!(target instanceof Mob mob)) {
            say(source, "§c该目标不是 Mob");
            return 0;
        }
        mob.setNoAi(!mob.isNoAi());
        say(source, "§e[debug] §fAI = " + !mob.isNoAi());
        return 1;
    }

    // =====================================================================
    //  伤害测试 / kill 测试
    // =====================================================================

    private static int damageTest(CommandSourceStack source, LivingEntity target, double amount) {
        float before = target.getHealth();
        Entity attacker = source.getEntity();
        boolean hurt = attacker instanceof LivingEntity living
                ? target.hurt(target.damageSources().mobAttack(living), (float) amount)
                : target.hurt(target.damageSources().generic(), (float) amount);
        say(source, String.format("§e[debug] §f施加 §c%.1f§f 点伤害 → %s，血量 %.1f → %.1f",
                amount, hurt ? "§a生效" : "§c免疫/无效", before, target.getHealth()));
        return hurt ? 1 : 0;
    }

    private static int killTest(CommandSourceStack source, LivingEntity target) {
        float before = target.getHealth();
        target.kill();
        boolean survived = !target.isRemoved() && target.getHealth() > 0.0F;
        say(source, String.format("§e[debug] §f调用 kill() → %s（血量 %.1f → %.1f）",
                survived ? "§a存活，免疫成功" : "§c已死亡", before, target.getHealth()));
        return survived ? 1 : 0;
    }

    // =====================================================================
    //  穿墙 / 路径
    // =====================================================================

    private static int phaseTest(CommandSourceStack source, LivingEntity target) {
        if (target instanceof LoliBossEntity boss) {
            boolean ok = boss.tryPhaseTowardsTarget();
            say(source, "§e[debug] §f强制穿墙 → " + (ok ? "§a成功" : "§c失败（墙太厚或无安全落点）"));
            return ok ? 1 : 0;
        }
        if (target instanceof Mob mob && mob.getTarget() != null) {
            mob.getNavigation().moveTo(mob.getTarget(), 1.5D);
            say(source, "§e[debug] §f该生物不是本模组 Boss，已改为普通寻路");
            return 1;
        }
        say(source, "§e[debug] §f该生物没有目标，无法测试穿墙");
        return 0;
    }

    private static int pathDebug(CommandSourceStack source, LivingEntity target) {
        Vec3 from = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        LivingEntity goal = target instanceof Mob mob && mob.getTarget() != null
                ? mob.getTarget()
                : (source.getEntity() instanceof LivingEntity living ? living : null);
        Vec3 to = goal != null
                ? goal.position().add(0.0D, goal.getBbHeight() * 0.5D, 0.0D)
                : from.add(8.0D, 0.0D, 0.0D);

        List<Vec3> points = new ArrayList<>();
        Vec3 delta = to.subtract(from);
        int steps = Math.max(1, (int) (delta.length() / 0.5D));
        for (int i = 0; i <= steps; i++) {
            points.add(from.add(delta.scale((double) i / steps)));
        }
        Feedback.pathParticles(source.getLevel(), points);

        BlockPos blocking = PathUtil.firstBlockingBlock(source.getLevel(), from, to, 64.0D);
        int thickness = PathUtil.maxSolidRun(source.getLevel(), from, to);
        say(source, String.format("§e[debug] §f路径 %d 点，墙体厚度 §f%d§f 格，首个阻挡方块 §f%s",
                points.size(), thickness, blocking == null ? "无" : blocking.toShortString()));
        return points.size();
    }

    // =====================================================================
    //  NBT
    // =====================================================================

    private static int nbtDump(CommandSourceStack source, LivingEntity target) {
        String snbt = target.saveWithoutId(new net.minecraft.nbt.CompoundTag()).toString();
        if (snbt.length() > 1500) {
            snbt = snbt.substring(0, 1500) + "…(已截断)";
        }
        say(source, "§b[NBT] §f" + snbt);
        return 1;
    }

    // =====================================================================
    //  方块检查 / 破坏
    // =====================================================================

    private static int blockInspect(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        BlockState state = level.getBlockState(pos);
        boolean breakable = SkyfolkData.blockPolicy().allows(level, pos);
        say(source, "§b=== 方块 " + pos.toShortString() + " ===");
        say(source, "§7ID §f" + ForgeRegistries.BLOCKS.getKey(state.getBlock()));
        say(source, String.format("§7硬度 §f%.2f§7  抗爆 §f%.2f",
                state.getDestroySpeed(level, pos), state.getExplosionResistance(level, pos, null)));
        say(source, "§7光照 §f" + level.getMaxLocalRawBrightness(pos)
                + "§7  流体 §f" + state.getFluidState().getType()
                + "§7  方块实体 §f" + state.hasBlockEntity());
        say(source, "§7Boss 能否破坏：§f" + (breakable ? "§a可以" : "§c不可以"));
        if (state.hasBlockEntity() && level.getBlockEntity(pos) != null) {
            String snbt = level.getBlockEntity(pos).saveWithFullMetadata().toString();
            if (snbt.length() > 600) {
                snbt = snbt.substring(0, 600) + "…(已截断)";
            }
            say(source, "§b[方块实体 NBT] §f" + snbt);
        }
        say(source, "§7属性 §f" + state.getValues());
        return 1;
    }

    private static int blockBreak(CommandSourceStack source, BlockPos pos) {
        ServerLevel level = source.getLevel();
        boolean wasBreakable = SkyfolkData.blockPolicy().allows(level, pos);
        boolean removed = level.destroyBlock(pos, true, source.getEntity());
        say(source, "§e[debug] §f破坏 " + pos.toShortString() + " → " + (removed ? "§a成功" : "§c失败")
                + "§7（该方块在 Boss 可破坏白名单内：§f" + wasBreakable + "§7）");
        return removed ? 1 : 0;
    }

    // =====================================================================
    //  台词自测
    // =====================================================================

    /** {@code /skylfolk debug taunt <类别>} —— 强制最近的 Boss 播一句该类台词。 */
    private static int taunt(CommandSourceStack source, String category) {
        var bosses = dev.skylfolk.loliboss.entity.LoliBossEntity.loaded();
        if (bosses.isEmpty()) {
            say(source, "§c当前没有已加载的 Boss，无法测试台词");
            return 0;
        }
        var boss = bosses.get(0);
        String line = boss.forceTaunt(category);
        if (line == null) {
            StringBuilder available = new StringBuilder();
            for (var c : dev.skylfolk.loliboss.taunt.BossTaunts.Category.values()) {
                if (available.length() > 0) {
                    available.append(", ");
                }
                available.append(c.key());
            }
            say(source, "§c未知的台词类别：§f" + category + "§c。可用：§7" + available);
            return 0;
        }
        say(source, "§e[debug] §f已播放 §a" + category + "§f 台词（共 "
                + dev.skylfolk.loliboss.taunt.BossTaunts.lines(
                        dev.skylfolk.loliboss.taunt.BossTaunts.Category.byKey(category).orElseThrow()).size()
                + " 句可选）");
        return 1;
    }
}
