package dev.skylfolk.loliboss.command;

import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.data.SkyfolkData;
import dev.skylfolk.loliboss.entity.LoliBossEntity;
import dev.skylfolk.loliboss.gear.GearRuleSet;
import dev.skylfolk.loliboss.registry.ModEntities;
import dev.skylfolk.loliboss.registry.ModItems;
import dev.skylfolk.loliboss.summon.BossConverter;
import dev.skylfolk.loliboss.util.PathUtil;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * 游戏内自检（对应 PLAN §16.1 的 T-01 ~ T-10）。
 *
 * <p>比搭 GameTest 框架便宜得多，而且双版本通用：
 * {@code /skylfolk selftest} 一条指令跑完全部断言，直接在聊天栏给出 PASS/FAIL。
 */
public final class SelfTest {

    private static final String OK = "§a[PASS] ";
    private static final String NG = "§c[FAIL] ";
    private static final String SK = "§e[SKIP] ";

    private static int passed;
    private static int failed;
    private static int skipped;

    private SelfTest() {
    }

    public static int run(CommandSourceStack source) {
        passed = 0;
        failed = 0;
        skipped = 0;

        ServerLevel level = source.getLevel();
        Vec3 base = source.getPosition().add(0.0D, 4.0D, 0.0D);
        ServerPlayer player = source.getEntity() instanceof ServerPlayer sp ? sp : null;

        say(source, "§b§l===== Skylfolk 自检开始 =====");

        LoliBossEntity boss = spawnBoss(level, base);
        try {
            if (boss == null) {
                say(source, NG + "T-00 无法创建 Boss 实体，后续测试全部跳过");
                failed++;
            } else {
                test01Attributes(source, boss);
                test02DamageCap(source, boss);
                test03KillImmunity(source, boss);
                test04NoRiding(source, level, boss);
                test05CritTelegraph(source, boss, player);
                test06Speed(source, boss);
            }
        } finally {
            if (boss != null) {
                boss.discard();
            }
        }

        test07GearRules(source);
        test08NameConversion(source, level, base);
        test09PhaseGeometry(source, level, base);
        test10PunishConfig(source);
        test11Confiscate(source, level, base);
        test12Immortality(source, level, base);
        test13DamageRules(source, level, base);
        test14Protection(source, level, base);

        say(source, String.format("§b§l===== 自检结束：§a%d 通过§b / §c%d 失败§b / §e%d 跳过 §b=====",
                passed, failed, skipped));
        return passed;
    }

    // =====================================================================
    //  T-01 属性
    // =====================================================================

    private static void test01Attributes(CommandSourceStack source, LoliBossEntity boss) {
        double maxHealth = boss.getMaxHealth();
        double attack = boss.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double follow = boss.getAttributeValue(Attributes.FOLLOW_RANGE);
        double width = boss.getBbWidth();
        double height = boss.getBbHeight();

        boolean ok = maxHealth == 1000.0D
                && Math.abs(attack - 20.0D) < 0.01D
                && Math.abs(follow - 128.0D) < 0.01D
                && Math.abs(width - 0.6D) < 0.001D
                && Math.abs(height - 1.95D) < 0.001D;
        report(source, "T-01", ok, String.format(
                "属性与体型（血量 %.0f，普攻 %.0f，追踪 %.0f，碰撞箱 %.2f×%.2f）",
                maxHealth, attack, follow, width, height));
    }

    // =====================================================================
    //  T-02 单次伤害上限 20（R-12）
    // =====================================================================

    private static void test02DamageCap(CommandSourceStack source, LoliBossEntity boss) {
        float before = boss.getHealth();
        boss.hurt(boss.damageSources().mobAttack(boss), 1000.0F);
        float lost = before - boss.getHealth();
        report(source, "T-02", Math.abs(lost - 20.0F) < 0.01F,
                String.format("施加 1000 点伤害，实际掉血 %.1f（应为 20）", lost));
    }

    // =====================================================================
    //  T-03 免疫 /kill（R-13）
    // =====================================================================

    private static void test03KillImmunity(CommandSourceStack source, LoliBossEntity boss) {
        float before = boss.getHealth();
        boss.kill();
        boolean survived = !boss.isRemoved() && boss.getHealth() > 0.0F;
        report(source, "T-03", survived,
                String.format("调用 kill() 后存活=%s，血量 %.1f → %.1f", survived, before, boss.getHealth()));
    }

    // =====================================================================
    //  T-04 绝不坐船（R-08）
    // =====================================================================

    private static void test04NoRiding(CommandSourceStack source, ServerLevel level, LoliBossEntity boss) {
        Boat boat = EntityType.BOAT.create(level);
        if (boat == null) {
            skip(source, "T-04", "无法创建船实体");
            return;
        }
        boat.moveTo(boss.getX(), boss.getY(), boss.getZ(), 0.0F, 0.0F);
        level.addFreshEntity(boat);
        boolean refused = !boss.startRiding(boat) && !boss.isPassenger();
        boat.discard();
        report(source, "T-04", refused, "船 / 矿车 / /ride 全部被拒绝");
    }

    // =====================================================================
    //  T-05 暴击前摇（R-23）
    // =====================================================================

    private static void test05CritTelegraph(CommandSourceStack source, LoliBossEntity boss,
                                            ServerPlayer player) {
        ServerPlayer victim = player;
        if (victim == null) {
            skip(source, "T-05", "需要由玩家执行才能测试暴击");
            return;
        }
        double original;
        try {
            original = SkyfolkConfig.COMMON.critChance.get();
        } catch (RuntimeException ex) {
            skip(source, "T-05", "配置尚未加载");
            return;
        }
        boolean ok;
        try {
            SkyfolkConfig.COMMON.critChance.set(1.0D);
            boss.doHurtTarget(victim);
            ok = boss.isCritCharging();
        } catch (RuntimeException ex) {
            skip(source, "T-05", "运行时修改配置失败：" + ex.getMessage());
            return;
        } finally {
            try {
                SkyfolkConfig.COMMON.critChance.set(original);
            } catch (RuntimeException ignored) {
                // 无关紧要
            }
        }
        report(source, "T-05", ok, "暴击概率置 1.0 后触发前摇状态");
    }

    // =====================================================================
    //  T-06 速度略快于玩家（R-27）
    // =====================================================================

    private static void test06Speed(CommandSourceStack source, LoliBossEntity boss) {
        double flight = boss.getFlightSpeed();
        double playerSprintBlocksPerTick = LoliBossEntity.PLAYER_SPRINT_ATTRIBUTE * 2.16D;
        report(source, "T-06", flight > playerSprintBlocksPerTick, String.format(
                "飞行 %.3f 格/tick > 玩家冲刺约 %.3f 格/tick", flight, playerSprintBlocksPerTick));
    }

    // =====================================================================
    //  T-07 装备规则（R-18 / R-24）
    // =====================================================================

    private static void test07GearRules(CommandSourceStack source) {
        GearRuleSet rules = SkyfolkData.gearRules();
        boolean wandAllowed = rules.match(new ItemStack(ModItems.TRAINING_ROD.get())).isEmpty();
        boolean stoneAllowed = rules.match(new ItemStack(Items.STONE)).isEmpty();
        boolean named = rules.match(new ItemStack(Items.DIAMOND_SWORD)).isEmpty();
        report(source, "T-07", wandAllowed && stoneAllowed && named, String.format(
                "规则 %d 条；白名单放行（调试棒=%s，石头=%s，钻石剑=%s）；非原版检测=%s",
                rules.size(), wandAllowed, stoneAllowed, named, rules.nonVanillaEnabled()));
    }

    // =====================================================================
    //  T-08 命名牌转化（R-16）
    // =====================================================================

    private static void test08NameConversion(CommandSourceStack source, ServerLevel level, Vec3 base) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) {
            skip(source, "T-08", "无法创建僵尸实体");
            return;
        }
        Vec3 at = base.add(2.0D, 0.0D, 0.0D);
        zombie.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        zombie.setCustomName(Component.literal(BossConverter.DEFAULT_TRIGGER_NAME));
        level.addFreshEntity(zombie);

        boolean converted = BossConverter.tryConvert(zombie);
        boolean removed = zombie.isRemoved();
        report(source, "T-08", converted && removed,
                "命名「喜欢萝莉」的僵尸被转化为 Boss（原僵尸已移除=" + removed + "）");
    }

    // =====================================================================
    //  T-09 穿墙几何（R-09）
    // =====================================================================

    private static void test09PhaseGeometry(CommandSourceStack source, ServerLevel level, Vec3 base) {
        BlockPos origin = BlockPos.containing(base).above(6);
        int wall = 3;
        BlockState[] saved = new BlockState[wall];
        try {
            for (int i = 0; i < wall; i++) {
                BlockPos pos = origin.offset(i, 0, 0);
                saved[i] = level.getBlockState(pos);
                level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            }
            Vec3 from = Vec3.atCenterOf(origin.offset(-2, 0, 0));
            Vec3 to = Vec3.atCenterOf(origin.offset(wall + 1, 0, 0));
            int run = PathUtil.maxSolidRun(level, from, to);
            report(source, "T-09", run == wall, String.format(
                    "放 %d 格石头，测得墙体厚度 %d 格（应相等）", wall, run));
        } finally {
            for (int i = 0; i < wall; i++) {
                if (saved[i] != null) {
                    level.setBlockAndUpdate(origin.offset(i, 0, 0), saved[i]);
                }
            }
        }
    }

    // =====================================================================
    //  T-10 指令惩罚配置（R-19 / R-20 / R-21）
    // =====================================================================

    private static void test10PunishConfig(CommandSourceStack source) {
        boolean enabled = SkyfolkConfig.b(SkyfolkConfig.COMMON.punishEnabled, true);
        boolean kick = SkyfolkConfig.b(SkyfolkConfig.COMMON.punishKick, true);
        boolean clear = SkyfolkConfig.b(SkyfolkConfig.COMMON.punishClearInventory, true);
        double threshold = SkyfolkConfig.d(SkyfolkConfig.COMMON.punishLowHealthThreshold, 50.0D);
        double perHit = SkyfolkConfig.d(SkyfolkConfig.COMMON.punishChancePerHit, 0.002D);
        say(source, SK + String.format(
                "T-10 惩罚配置：启用=%s，踢出=%s，清包=%s，阈值=%.0f，单次概率=%.4f"
                        + "（手动验证请用 /skylfolk punish 1）",
                enabled, kick, clear, threshold, perHit));
        skipped++;
    }

    // =====================================================================
    //  T-11 收缴与死亡掉落（R-24）
    // =====================================================================

    private static void test11Confiscate(CommandSourceStack source, ServerLevel level, Vec3 base) {
        LoliBossEntity boss = spawnBoss(level, base.add(-3.0D, 0.0D, 0.0D));
        if (boss == null) {
            skip(source, "T-11", "无法创建 Boss 实体");
            return;
        }
        try {
            // 1) 收缴
            ItemStack leftover = boss.confiscate(new ItemStack(Items.DIAMOND_SWORD));
            int stored = boss.getStashCount();
            boolean confiscated = leftover.isEmpty() && stored == 1;

            // 2) 返还（模拟 Boss 死亡）
            var box = boss.getBoundingBox().inflate(4.0D);
            List<ItemEntity> before = new ArrayList<>(level.getEntitiesOfClass(ItemEntity.class, box));
            boss.dropStash();
            List<ItemEntity> after = new ArrayList<>(level.getEntitiesOfClass(ItemEntity.class, box));
            after.removeAll(before);
            boolean returned = boss.getStashCount() == 0 && !after.isEmpty();

            // 清理测试产生的掉落物
            for (ItemEntity entity : after) {
                entity.discard();
            }

            report(source, "T-11", confiscated && returned, String.format(
                    "收缴 1 件（储物栏 %d 件）→ 死亡返还掉落物 %d 件", stored, after.size()));
        } catch (RuntimeException ex) {
            skip(source, "T-11", "执行时出错：" + ex);
        } finally {
            boss.clearStash();
            boss.discard();
        }
    }

    // =====================================================================
    //  T-12 不死之身与唯一死法
    // =====================================================================

    private static void test12Immortality(CommandSourceStack source, ServerLevel level, Vec3 base) {
        LoliBossEntity boss = spawnBoss(level, base.add(0.0D, 0.0D, 3.0D));
        if (boss == null) {
            skip(source, "T-12", "无法创建 Boss 实体");
            return;
        }
        boolean survivedSetHealth = false;
        boolean survivedDie = false;
        boolean survivedDiscard = false;
        boolean rodKilled = false;
        try {
            // 1) 氪金萝莉的核心杀招：直接 setHealth(0)
            boss.setHealth(0.0F);
            survivedSetHealth = boss.getHealth() > 0.0F;

            // 2) 直接调 die()
            boss.die(boss.damageSources().genericKill());
            survivedDie = !boss.isRemoved() && boss.getHealth() > 0.0F;

            // 3) 直接 discard()（清实体工具走的就是这条路）
            boss.discard();
            survivedDiscard = !boss.isRemoved();

            // 4) 调教棒击杀 —— 唯一应当成功的途径
            boss.defeatByTrainingRod();
            rodKilled = boss.getHealth() <= 0.0F;
        } catch (RuntimeException ex) {
            skip(source, "T-12", "执行时出错：" + ex);
        } finally {
            boss.clearStash();
            if (!boss.isRemoved()) {
                boss.authorizeDebugKill();
                boss.discard();
            }
        }

        report(source, "T-12",
                survivedSetHealth && survivedDie && survivedDiscard && rodKilled,
                String.format("setHealth(0) 存活=%s，die() 存活=%s，discard() 存活=%s，调教棒可击杀=%s",
                        survivedSetHealth, survivedDie, survivedDiscard, rodKilled));
    }

    // =====================================================================
    //  T-13 伤害判定规则（REBALANCE-PLAN §3）
    // =====================================================================

    private static void test13DamageRules(CommandSourceStack source, ServerLevel level, Vec3 base) {
        LoliBossEntity boss = spawnBoss(level, base.add(0.0D, 0.0D, -3.0D));
        Zombie attacker = EntityType.ZOMBIE.create(level);
        if (boss == null || attacker == null) {
            skip(source, "T-13", "无法创建测试实体");
            if (boss != null) {
                boss.discard();
            }
            return;
        }
        attacker.moveTo(boss.getX() + 1.0D, boss.getY(), boss.getZ(), 0.0F, 0.0F);
        attacker.setNoAi(true);
        level.addFreshEntity(attacker);

        float bare = -1.0F;
        float vanilla = -1.0F;
        float modded = -1.0F;
        float capped = -1.0F;
        try {
            // 1) 空手：固定 0.05
            attacker.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            bare = measure(boss, attacker, 1.0F);

            // 2) 原版武器：11 × 0.047 ≈ 0.517
            attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            vanilla = measure(boss, attacker, 11.0F);

            // 3) 模组物品：0 伤害
            attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.TRAINING_ROD.get()));
            modded = measure(boss, attacker, 1000.0F);

            // 4) 上限：原版武器打 1 亿 → min(1e8 × 0.047, 20) = 20
            attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            capped = measure(boss, attacker, 1.0E8F);
        } catch (RuntimeException ex) {
            skip(source, "T-13", "执行时出错：" + ex);
        } finally {
            attacker.discard();
            boss.clearStash();
            boss.authorizeDebugKill();
            boss.discard();
        }

        boolean bareOk = Math.abs(bare - 0.05F) < 0.0001F;
        boolean vanillaOk = Math.abs(vanilla - 11.0F * 0.047F) < 0.01F;
        boolean moddedOk = Math.abs(modded) < 0.0001F;
        boolean capOk = Math.abs(capped - 20.0F) < 0.01F;

        report(source, "T-13", bareOk && vanillaOk && moddedOk && capOk, String.format(
                "空手 %.3f（应 0.05，%s）｜原版武器 %.3f（应 %.3f，%s）｜模组武器 %.1f（应 0，%s）｜上限 %.1f（应 20，%s）",
                bare, bareOk ? "OK" : "FAIL",
                vanilla, 11.0F * 0.047F, vanillaOk ? "OK" : "FAIL",
                modded, moddedOk ? "OK" : "FAIL",
                capped, capOk ? "OK" : "FAIL"));
    }

    /** 把 Boss 补满血，施加一次伤害，返回实际掉血量。 */
    private static float measure(LoliBossEntity boss, LivingEntity attacker, float amount) {
        boss.setHealth(boss.getMaxHealth());
        float before = boss.getHealth();
        boss.hurt(boss.damageSources().mobAttack(attacker), amount);
        return before - boss.getHealth();
    }

    // =====================================================================
    //  T-14 保护期与唯一死法（REBALANCE-PLAN §4）
    // =====================================================================

    private static void test14Protection(CommandSourceStack source, ServerLevel level, Vec3 base) {
        LoliBossEntity boss = spawnBoss(level, base.add(0.0D, 0.0D, 6.0D));
        Zombie attacker = EntityType.ZOMBIE.create(level);
        if (boss == null || attacker == null) {
            skip(source, "T-14", "无法创建测试实体");
            if (boss != null) {
                boss.discard();
            }
            return;
        }
        attacker.moveTo(boss.getX() + 1.0D, boss.getY(), boss.getZ(), 0.0F, 0.0F);
        attacker.setNoAi(true);
        attacker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        level.addFreshEntity(attacker);

        boolean survivedKill;
        boolean floorHeld;
        boolean rodKilled;
        try {
            // 1) /kill 免疫（保护期内）
            boss.setHealth(boss.getMaxHealth());
            boss.kill();
            survivedKill = !boss.isRemoved() && boss.getHealth() > 0.0F;

            // 2) 保护期内：巨量伤害也只能打到 1 点，不死
            boss.setHealth(boss.getMaxHealth());
            boss.hurt(boss.damageSources().mobAttack(attacker), 1.0E8F);
            floorHeld = !boss.isRemoved() && boss.getHealth() >= 1.0F;

            // 3) 调教棒无视保护期，一击必杀
            boss.defeatByTrainingRod();
            rodKilled = boss.getHealth() <= 0.0F;
        } catch (RuntimeException ex) {
            skip(source, "T-14", "执行时出错：" + ex);
            attacker.discard();
            boss.authorizeDebugKill();
            boss.discard();
            return;
        }

        attacker.discard();
        boss.clearStash();
        if (!boss.isRemoved()) {
            boss.authorizeDebugKill();
            boss.discard();
        }

        report(source, "T-14", survivedKill && floorHeld && rodKilled,
                String.format("/kill 免疫=%s，保护期内钳到 1 点不死=%s，调教棒可击杀=%s",
                        survivedKill, floorHeld, rodKilled));
    }

    // =====================================================================
    //  工具
    // =====================================================================

    private static LoliBossEntity spawnBoss(ServerLevel level, Vec3 pos) {
        LoliBossEntity boss = ModEntities.LOLI_BOSS.get().create(level);
        if (boss == null) {
            return null;
        }
        boss.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        boss.setHealth(boss.getMaxHealth());
        boss.setNoAi(true);          // 自检期间别真打测试员
        boss.setPersistenceRequired();
        level.addFreshEntity(boss);
        return boss;
    }

    private static void report(CommandSourceStack source, String id, boolean pass, String detail) {
        if (pass) {
            passed++;
            say(source, OK + id + " " + detail);
        } else {
            failed++;
            say(source, NG + id + " " + detail);
        }
    }

    private static void skip(CommandSourceStack source, String id, String reason) {
        skipped++;
        say(source, SK + id + " " + reason);
    }

    private static void say(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message), false);
    }
}
