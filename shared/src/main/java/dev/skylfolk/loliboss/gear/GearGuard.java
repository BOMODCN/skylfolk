package dev.skylfolk.loliboss.gear;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.config.SkyfolkConfig.GearScanTargets;
import dev.skylfolk.loliboss.data.SkyfolkData;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.util.Feedback;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 装备守卫（需求 R-18 / R-24）。
 *
 * <p>Boss AI 检测系统：
 * <ol>
 *   <li>每 {@code gearScanIntervalTicks} tick 扫描目标玩家的装备槽与饰品栏；</li>
 *   <li>命中 {@link GearRuleSet} 规则 → 给玩家聊天 + 动作栏 + 标题提示；</li>
 *   <li>按 {@link GearStripAction} 卸下 / 删除 / 掉落违规物品；</li>
 *   <li>写 WARN 日志（可选附带完整 SNBT），方便服主排查甚至把物品还回去。</li>
 * </ol>
 *
 * <p>{@link #attackerHasBannedGear(Entity)} 被 {@code DamagePolicy} 复用：
 * 拿着违规武器打 Boss = 0 伤害。它<b>只看主手/副手</b>并带短时缓存 ——
 * 护甲交给周期扫描，避免高频攻击时每一下都做 6 槽 + Curios 反射。
 */
public final class GearGuard {

    /** 周期扫描的装备槽顺序。 */
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    /** 攻击判定只看这两个槽 —— 决定这一刀算不算违规。 */
    private static final EquipmentSlot[] WEAPON_SLOTS = {
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND
    };

    /** 一处违规记录。{@code slot} 为 null 表示来自饰品栏。 */
    public record Violation(ItemStack stack, @Nullable EquipmentSlot slot, GearRule rule, boolean curio) {
    }

    /** 攻击者违规判定的缓存条目。 */
    private record AttackerCache(long expiryTick, boolean banned) {
    }

    private static final Map<UUID, Long> NOTIFY_COOLDOWN = new HashMap<>();
    private static final Map<UUID, Integer> WARN_COUNTER = new HashMap<>();
    private static final Map<UUID, AttackerCache> ATTACKER_CACHE = new HashMap<>();

    /** 缓存/冷却表的清理周期（tick）。大服务器上跑几天也不会把内存吃光。 */
    private static final long CACHE_TTL_TICKS = 20L * 300L;

    private static int tickCounter;
    private static int cleanupCounter;

    private GearGuard() {
    }

    public static boolean enabled() {
        return SkyfolkConfig.b(SkyfolkConfig.COMMON.enableMod, true)
                && SkyfolkConfig.b(SkyfolkConfig.COMMON.gearGuardEnabled, true);
    }

    public static GearRuleSet rules() {
        return SkyfolkData.gearRules();
    }

    // =====================================================================
    //  判定（供 DamagePolicy 复用）
    // =====================================================================

    /** 全量扫描：6 个装备槽 + 饰品栏。 */
    @Nullable
    public static Violation find(LivingEntity entity) {
        GearRuleSet rules = rules();
        for (EquipmentSlot slot : WEAPON_SLOTS) {
            Violation violation = checkSlot(rules, entity, slot);
            if (violation != null) {
                return violation;
            }
        }
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            Violation violation = checkSlot(rules, entity, slot);
            if (violation != null) {
                return violation;
            }
        }
        for (ItemStack stack : CuriosCompat.getEquipped(entity)) {
            Optional<GearRule> rule = rules.match(stack, EquipmentSlot.MAINHAND);
            if (rule.isPresent()) {
                return new Violation(stack, null, rule.get(), true);
            }
        }
        return null;
    }

    @Nullable
    private static Violation checkSlot(GearRuleSet rules, LivingEntity entity, EquipmentSlot slot) {
        ItemStack stack = entity.getItemBySlot(slot);
        Optional<GearRule> rule = rules.match(stack, slot);
        return rule.map(gearRule -> new Violation(stack, slot, gearRule, false)).orElse(null);
    }

    /**
     * 攻击者是否手持违规武器。
     *
     * <p>只查主手 / 副手，并带 {@code attackerCacheTicks} 的缓存 ——
     * 这个方法在每次 Boss 受伤时都会被调用，高频武器下不能做全量扫描。
     */
    public static boolean attackerHasBannedGear(Entity attacker) {
        if (!enabled() || !(attacker instanceof LivingEntity living)) {
            return false;
        }
        long now = living.level().getGameTime();
        UUID id = living.getUUID();
        AttackerCache cached = ATTACKER_CACHE.get(id);
        if (cached != null && now < cached.expiryTick()) {
            return cached.banned();
        }

        GearRuleSet rules = rules();
        boolean banned = false;
        for (EquipmentSlot slot : WEAPON_SLOTS) {
            if (rules.match(living.getItemBySlot(slot), slot).isPresent()) {
                banned = true;
                break;
            }
        }
        ATTACKER_CACHE.put(id, new AttackerCache(now + 20L, banned));
        return banned;
    }

    // =====================================================================
    //  周期扫描
    // =====================================================================

    public static void tick(MinecraftServer server) {
        if (!enabled()) {
            return;
        }
        // 每 5 分钟清一次缓存表，避免长时间运行内存只增不减
        if (++cleanupCounter >= 6000) {
            cleanupCounter = 0;
            ServerLevel overworld = server.overworld();
            if (overworld != null) {
                long now = overworld.getGameTime();
                ATTACKER_CACHE.entrySet().removeIf(entry -> now >= entry.getValue().expiryTick());
                NOTIFY_COOLDOWN.entrySet().removeIf(entry -> now - entry.getValue() > CACHE_TTL_TICKS);
                WARN_COUNTER.keySet().removeIf(uuid -> !NOTIFY_COOLDOWN.containsKey(uuid));
            }
        }

        int interval = Math.max(1, SkyfolkConfig.i(SkyfolkConfig.COMMON.gearScanIntervalTicks, 10));
        if (++tickCounter < interval) {
            return;
        }
        tickCounter = 0;

        boolean allPlayers = SkyfolkConfig.e(SkyfolkConfig.COMMON.gearScanTargets,
                GearScanTargets.TARGET_ONLY) == GearScanTargets.ALL_PLAYERS_IN_RANGE;

        for (LoliBossEntity boss : LoliBossEntity.loaded()) {
            if (!boss.isAlive() || !(boss.level() instanceof ServerLevel level)) {
                continue;
            }
            if (allPlayers) {
                double radius = SkyfolkConfig.d(SkyfolkConfig.COMMON.gearNotifyRadius, 32.0D);
                List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class,
                        boss.getBoundingBox().inflate(radius));
                for (ServerPlayer player : players) {
                    scan(boss, player);
                }
            } else if (boss.getTarget() instanceof ServerPlayer target) {
                scan(boss, target);
            }
        }
    }

    private static void scan(LoliBossEntity boss, ServerPlayer player) {
        Violation violation = find(player);
        if (violation == null) {
            WARN_COUNTER.remove(player.getUUID());
            return;
        }
        if (player.isCreative() || player.isSpectator()) {
            // 管理员调试状态不扒装备，只提示
            notify(player, violation, true);
            return;
        }
        strip(boss, player, violation);
    }

    // =====================================================================
    //  处理
    // =====================================================================

    public static void strip(LoliBossEntity boss, ServerPlayer player, Violation violation) {
        // 宽限：warnBeforeStrip = N 时先警告 N 次，第 N+1 次才真动手。
        // 大整合包里万一误判，玩家至少有一次机会把东西收起来。
        int grace = SkyfolkConfig.i(SkyfolkConfig.COMMON.warnBeforeStrip, 0);
        if (grace > 0) {
            int warned = WARN_COUNTER.merge(player.getUUID(), 1, Integer::sum);
            if (warned <= grace) {
                notify(player, violation, true);
                return;
            }
        }
        WARN_COUNTER.remove(player.getUUID());

        notify(player, violation, false);
        Feedback.gearDetected(boss, player);

        // 1) 从玩家身上取下物品
        List<ItemStack> taken = new ArrayList<>();
        if (violation.curio()) {
            taken.addAll(CuriosCompat.take(player, violation.stack()));
        } else if (violation.slot() != null) {
            ItemStack result = GearStripAction.current().apply(player, violation.slot(), violation.stack());
            if (!result.isEmpty()) {
                taken.add(result);
            }
        }

        // 2) 交给 Boss 收缴；储物栏放不下的部分掉在玩家脚下，绝不凭空吞掉
        for (ItemStack stack : taken) {
            ItemStack leftover = boss.confiscate(stack);
            if (!leftover.isEmpty()) {
                GearStripAction.dropAt(player, leftover);
                boss.tauntStashFull();
                player.displayClientMessage(Component.translatable(
                        "msg.skylfolk.gear_stash_full", leftover.getHoverName()), false);
            }
        }

        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.gearClearInventoryToo, false)) {
            player.getInventory().clearContent();
        }

        // 记全量日志：万一误判，服主可以照着 SNBT 把物品还回去
        if (SkyfolkConfig.b(SkyfolkConfig.COMMON.logStrippedNbt, true)) {
            Skylfolk.LOG.warn("[skylfolk] 已从 {} 剥离违规装备「{}」（规则：{}，处理方式：{}）NBT={}",
                    player.getGameProfile().getName(),
                    violation.stack().getHoverName().getString(),
                    violation.rule().describe(),
                    GearStripAction.current(),
                    violation.stack().copy().save(new net.minecraft.nbt.CompoundTag()).toString());
        } else {
            Skylfolk.LOG.warn("[skylfolk] 已从 {} 剥离违规装备「{}」（规则：{}）",
                    player.getGameProfile().getName(),
                    violation.stack().getHoverName().getString(),
                    violation.rule().describe());
        }
    }

    private static void notify(ServerPlayer player, Violation violation, boolean previewOnly) {
        long now = player.level().getGameTime();
        long cooldown = SkyfolkConfig.i(SkyfolkConfig.COMMON.gearNotifyCooldownTicks, 40);
        Long until = NOTIFY_COOLDOWN.get(player.getUUID());
        if (until != null && now < until) {
            return;
        }
        NOTIFY_COOLDOWN.put(player.getUUID(), now + Math.max(1L, cooldown));

        Component itemName = violation.stack().getHoverName();
        Component ruleName = Component.literal(violation.rule().describe());
        player.displayClientMessage(
                Component.translatable(previewOnly
                        ? "msg.skylfolk.gear_preview" : "msg.skylfolk.gear_banned", itemName, ruleName), false);
        player.displayClientMessage(Component.translatable("msg.skylfolk.gear_actionbar"), true);
        Feedback.title(player,
                Component.translatable("msg.skylfolk.gear_title"),
                Component.translatable(previewOnly
                        ? "msg.skylfolk.gear_subtitle_preview" : "msg.skylfolk.gear_subtitle", itemName));
    }

    /** 调试用：清掉所有缓存。 */
    public static void clearCaches() {
        NOTIFY_COOLDOWN.clear();
        WARN_COUNTER.clear();
        ATTACKER_CACHE.clear();
    }
}
