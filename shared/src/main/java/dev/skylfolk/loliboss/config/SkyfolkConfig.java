package dev.skylfolk.loliboss.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import dev.skylfolk.loliboss.gear.GearStripAction;
import net.minecraft.world.BossEvent;
import net.minecraftforge.common.ForgeConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

/**
 * 全部可调参数（对应 PLAN.md §11.1）。服务端权威（COMMON 类型）。
 *
 * <p>属性类配置在 {@code EntityAttributeCreationEvent} 期间读取。该事件早于玩家进服，
 * 但为防"配置尚未加载"导致 {@code IllegalStateException}，这里统一走
 * {@link #d}/{@link #i}/{@link #b} 这类带默认值的兜底读取。
 */
public final class SkyfolkConfig {

    public static final Common COMMON;
    public static final ForgeConfigSpec SPEC;

    static {
        Pair<Common, ForgeConfigSpec> pair = new ForgeConfigSpec.Builder().configure(Common::new);
        COMMON = pair.getLeft();
        SPEC = pair.getRight();
    }

    private SkyfolkConfig() {
    }

    public static final class Common {

        // ----- general ------------------------------------------------------
        public final ForgeConfigSpec.BooleanValue enableMod;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> bossTriggerNames;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> convertibleTypes;
        public final ForgeConfigSpec.IntValue scanIntervalTicks;
        public final ForgeConfigSpec.DoubleValue convertRadiusBlocks;
        public final ForgeConfigSpec.BooleanValue summonLightning;
        public final ForgeConfigSpec.BooleanValue revertOnRename;

        // ----- boss ---------------------------------------------------------
        public final ForgeConfigSpec.DoubleValue maxHealth;
        public final ForgeConfigSpec.DoubleValue attackDamage;
        public final ForgeConfigSpec.DoubleValue movementSpeed;
        public final ForgeConfigSpec.DoubleValue flightSpeedFactor;
        public final ForgeConfigSpec.DoubleValue farChaseDistance;
        public final ForgeConfigSpec.DoubleValue farChaseMultiplier;
        public final ForgeConfigSpec.DoubleValue maxFlightSpeed;
        public final ForgeConfigSpec.DoubleValue followRange;
        public final ForgeConfigSpec.DoubleValue hardFollowRange;
        public final ForgeConfigSpec.DoubleValue knockbackResistance;
        public final ForgeConfigSpec.BooleanValue disableHurtImmunity;
        public final ForgeConfigSpec.BooleanValue ignoreInvisibility;
        public final ForgeConfigSpec.BooleanValue canFly;
        public final ForgeConfigSpec.BooleanValue canBreakBlocks;
        public final ForgeConfigSpec.BooleanValue canPhaseThroughWalls;
        public final ForgeConfigSpec.BooleanValue ignoresLineOfSight;
        public final ForgeConfigSpec.BooleanValue canRideVehicles;
        public final ForgeConfigSpec.BooleanValue immuneExternalKill;
        public final ForgeConfigSpec.IntValue xpReward;
        public final ForgeConfigSpec.BooleanValue invulnerable;
        public final ForgeConfigSpec.IntValue protectionTicks;
        public final ForgeConfigSpec.BooleanValue rodIgnoresProtection;
        public final ForgeConfigSpec.BooleanValue bossBarEnabled;
        public final ForgeConfigSpec.EnumValue<BossEvent.BossBarColor> bossBarColor;
        public final ForgeConfigSpec.BooleanValue bossBarShowNumbers;
        public final ForgeConfigSpec.BooleanValue bossBarCreateWorldFog;
        public final ForgeConfigSpec.IntValue attackIntervalTicks;
        public final ForgeConfigSpec.BooleanValue excludeLoliPickaxeTargets;

        // ----- combat -------------------------------------------------------
        public final ForgeConfigSpec.DoubleValue perHitDamageCap;
        public final ForgeConfigSpec.DoubleValue bareHandDamage;
        public final ForgeConfigSpec.DoubleValue vanillaWeaponMultiplier;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> vanillaNamespaces;
        public final ForgeConfigSpec.EnumValue<OverflowMode> overflowMode;
        public final ForgeConfigSpec.BooleanValue legitDamageWhitelistEnabled;
        public final ForgeConfigSpec.BooleanValue logBlockedDamageTypes;
        public final ForgeConfigSpec.BooleanValue immuneKillCommand;
        public final ForgeConfigSpec.BooleanValue immuneVoidDamage;
        public final ForgeConfigSpec.DoubleValue critChance;
        public final ForgeConfigSpec.DoubleValue critDamage;
        public final ForgeConfigSpec.IntValue critTelegraphTicks;

        // ----- gear_guard ---------------------------------------------------
        public final ForgeConfigSpec.BooleanValue gearGuardEnabled;
        public final ForgeConfigSpec.IntValue gearScanIntervalTicks;
        public final ForgeConfigSpec.EnumValue<GearScanTargets> gearScanTargets;
        public final ForgeConfigSpec.BooleanValue banNonVanillaWeapons;
        public final ForgeConfigSpec.BooleanValue nonVanillaWeaponsOnly;
        public final ForgeConfigSpec.IntValue warnBeforeStrip;
        public final ForgeConfigSpec.BooleanValue logStrippedNbt;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> nonVanillaWhitelist;
        public final ForgeConfigSpec.DoubleValue bannedAttackDamageThreshold;
        public final ForgeConfigSpec.EnumValue<GearStripAction> gearStripAction;
        public final ForgeConfigSpec.IntValue stashSlots;
        public final ForgeConfigSpec.BooleanValue dropStashOnRemove;
        public final ForgeConfigSpec.BooleanValue gearClearInventoryToo;
        public final ForgeConfigSpec.IntValue gearNotifyCooldownTicks;
        public final ForgeConfigSpec.DoubleValue gearNotifyRadius;

        // ----- punish -------------------------------------------------------
        public final ForgeConfigSpec.BooleanValue punishEnabled;
        public final ForgeConfigSpec.DoubleValue punishLowHealthThreshold;
        public final ForgeConfigSpec.DoubleValue punishChancePerHit;
        public final ForgeConfigSpec.DoubleValue punishChancePerSecond;
        public final ForgeConfigSpec.IntValue punishCooldownTicks;
        public final ForgeConfigSpec.IntValue punishPerPlayerImmunityTicks;
        public final ForgeConfigSpec.IntValue punishTelegraphTicks;
        public final ForgeConfigSpec.BooleanValue punishKick;
        public final ForgeConfigSpec.BooleanValue punishClearInventory;
        public final ForgeConfigSpec.ConfigValue<String> punishKickReason;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> punishExempt;
        public final ForgeConfigSpec.ConfigValue<List<? extends String>> punishExtraCommands;

        // ----- movement -----------------------------------------------------
        public final ForgeConfigSpec.IntValue breakIntervalTicks;
        public final ForgeConfigSpec.DoubleValue breakMaxHardness;
        public final ForgeConfigSpec.BooleanValue breakBlockEntities;
        public final ForgeConfigSpec.DoubleValue breakMaxDistance;
        public final ForgeConfigSpec.DoubleValue phaseDistance;
        public final ForgeConfigSpec.IntValue phaseMaxThickness;
        public final ForgeConfigSpec.IntValue phaseCooldownTicks;
        public final ForgeConfigSpec.IntValue phaseChargeTicks;
        public final ForgeConfigSpec.IntValue stuckTicksBeforePhase;

        // ----- taunt --------------------------------------------------------
        public final ForgeConfigSpec.BooleanValue tauntEnabled;
        public final ForgeConfigSpec.IntValue tauntAmbientMinTicks;
        public final ForgeConfigSpec.IntValue tauntAmbientMaxTicks;
        public final ForgeConfigSpec.IntValue tauntGlobalCooldownTicks;
        public final ForgeConfigSpec.DoubleValue tauntRadius;
        public final Map<String, ForgeConfigSpec.BooleanValue> tauntCategoryEnabled = new LinkedHashMap<>();

        // ----- haunt --------------------------------------------------------
        public final ForgeConfigSpec.BooleanValue hauntEnabled;
        public final ForgeConfigSpec.BooleanValue hauntRemovable;
        public final ForgeConfigSpec.DoubleValue hauntSpawnOffsetY;

        // ----- training_rod ------------------------------------------------
        public final ForgeConfigSpec.BooleanValue rodEnabled;
        public final ForgeConfigSpec.BooleanValue rodRequiresOp;
        public final ForgeConfigSpec.DoubleValue rodProjectileSpeed;
        public final ForgeConfigSpec.IntValue rodCooldownTicks;
        public final ForgeConfigSpec.BooleanValue logPunish;

        Common(ForgeConfigSpec.Builder b) {
            b.comment("通用设置").push("general");
            enableMod = b.comment("总开关。关闭后命名牌不再触发转化，调试棒也失效。")
                    .define("enableMod", true);
            bossTriggerNames = b.comment("命名牌触发名（可多个别名）。命名僵尸为该名字会自动转化为 Boss。")
                    .defineList("bossTriggerNames",
                            List.of("\u559c\u6b22\u841d\u8389"),
                            o -> o instanceof String);
            convertibleTypes = b.comment("可转化的实体类型 ID。")
                    .defineList("convertibleTypes",
                            List.of("minecraft:zombie"),
                            o -> o instanceof String);
            scanIntervalTicks = b.comment("周期扫描命名僵尸的间隔（tick）。")
                    .defineInRange("scanIntervalTicks", 20, 1, 200);
            convertRadiusBlocks = b.comment("周期扫描以玩家为中心的半径（格）。")
                    .defineInRange("convertRadiusBlocks", 64.0D, 8.0D, 256.0D);
            summonLightning = b.comment("转化时是否召唤真实闪电（默认否，避免点燃地形）。")
                    .define("summonLightning", false);
            revertOnRename = b.comment("把 Boss 重命名为其他名字时，是否退回僵尸。")
                    .define("revertOnRename", false);
            b.pop();

            b.comment("Boss 本体数值").push("boss");
            maxHealth = b.comment("最大血量。").defineInRange("maxHealth", 1000.0D, 1.0D, 100000.0D);
            attackDamage = b.comment("普攻伤害。").defineInRange("attackDamage", 20.0D, 0.0D, 10000.0D);
            movementSpeed = b.comment("MOVEMENT_SPEED 属性。玩家步行=0.1，冲刺≈0.13。")
                    .defineInRange("movementSpeed", 0.145D, 0.01D, 1.0D);
            flightSpeedFactor = b.comment("属性→实际飞行速度(格/tick)的换算系数。0.1 属性 ×2.16 ≈ 玩家步行速度。")
                    .defineInRange("flightSpeedFactor", 2.16D, 0.1D, 20.0D);
            farChaseDistance = b.comment("超过该距离启用远程冲刺加成（格）。")
                    .defineInRange("farChaseDistance", 16.0D, 2.0D, 256.0D);
            farChaseMultiplier = b.comment("远程冲刺倍率。")
                    .defineInRange("farChaseMultiplier", 1.35D, 1.0D, 10.0D);
            maxFlightSpeed = b.comment("飞行速度硬上限（格/tick）。")
                    .defineInRange("maxFlightSpeed", 0.40D, 0.05D, 5.0D);
            followRange = b.comment("追踪范围（格）。")
                    .defineInRange("followRange", 128.0D, 8.0D, 512.0D);
            hardFollowRange = b.comment("绝对追踪半径（格）。无目标时按这个半径搜索最近的玩家。")
                    .defineInRange("hardFollowRange", 256.0D, 16.0D, 1024.0D);
            knockbackResistance = b.comment("击退抗性，1.0 = 完全不被击退（防止被连击锁死）。")
                    .defineInRange("knockbackResistance", 1.0D, 0.0D, 1.0D);
            disableHurtImmunity = b.comment("关闭原版受击无敌帧。开启后多人围殴每一刀都生效，限伤逻辑成为唯一节流阀。")
                    .define("disableHurtImmunity", true);
            ignoreInvisibility = b.comment("无视隐身。").define("ignoreInvisibility", true);
            canFly = b.comment("是否会飞行。").define("canFly", true);
            canBreakBlocks = b.comment("是否会挖方块。").define("canBreakBlocks", true);
            canPhaseThroughWalls = b.comment("是否会穿墙瞬移。").define("canPhaseThroughWalls", true);
            ignoresLineOfSight = b.comment("索敌是否无视视线（透视）。").define("ignoresLineOfSight", true);
            canRideVehicles = b.comment("是否允许坐船/矿车。需求要求 false。").define("canRideVehicles", false);
            immuneExternalKill = b.comment("""
                    免疫外部模组的"秒杀式移除"。
                    开启后，只要 Boss 血量还大于 0，其它模组直接调用 remove(KILLED) 也会被拒绝。
                    合法死亡时血量已经是 0，因此正常击杀完全不受影响。""")
                    .define("immuneExternalKill", true);
            xpReward = b.comment("击杀掉落经验。").defineInRange("xpReward", 500, 0, 100000);
            invulnerable = b.comment("""
                    Boss 是否完全免疫一切外来伤害（默认开启，照搬「氪金萝莉」）。
                    开启后刀砍、爆炸、岩浆、/kill、其它模组的秒杀与清实体工具全部无效，
                    血量永远是 1000/1000，唯一能击败它的是本模组的「调教棒」。
                    关掉它会启用 combat 一节里的原版武器伤害规则（默认倍率 0.047）。""")
                    .define("invulnerable", true);
            protectionTicks = b.comment("""
                    召唤后的保护期（tick）。默认 0 = 关闭。
                    设为正数（例如 18000 = 15 分钟）时：保护期内原版武器照常造成伤害，
                    但血量锁死最低 1 点杀不死；满保护期的那一刻当场回满血。
                    注意：完全免疫（invulnerable = true）时这个机制没有意义，因为它本来就伤不到。""")
                    .defineInRange("protectionTicks", 0, 0, 72000);
            rodIgnoresProtection = b.comment("""
                    调教棒是否无视保护期。
                    true（默认）：拿着调教棒可以随时秒掉刚召唤出来的 Boss。
                    false：保护期内连调教棒也无效，必须等满 15 分钟。""")
                    .define("rodIgnoresProtection", true);
            bossBarEnabled = b.comment("显示末影龙式 Boss 血条（屏幕正上方）。")
                    .define("bossBarEnabled", true);
            bossBarColor = b.comment("血条颜色。末影龙是 PINK。")
                    .defineEnum("bossBarColor", BossEvent.BossBarColor.PINK);
            bossBarShowNumbers = b.comment("血条标题里带上「当前血量 / 最大血量」。")
                    .define("bossBarShowNumbers", true);
            bossBarCreateWorldFog = b.comment("""
                    血条存在时压暗天空（末影龙会这么做）。
                    普通 Boss 建议保持关闭，否则玩家在世界里会觉得天色诡异。""")
                    .define("bossBarCreateWorldFog", false);
            attackIntervalTicks = b.comment("攻击间隔（tick）。氪金萝莉是 5，原版僵尸是 20。")
                    .defineInRange("attackIntervalTicks", 5, 1, 200);
            excludeLoliPickaxeTargets = b.comment("""
                    不把「氪金萝莉」模组的萝莉实体当作攻击目标。
                    原因：那只萝莉因自身白名单机制几乎完全免伤，Boss 打它纯属白费力气，
                    而且它的击杀经验是 Integer.MAX_VALUE（Boss 一旦"击杀"它会喷出海量经验）。""")
                    .define("excludeLoliPickaxeTargets", true);
            b.pop();

            b.comment("伤害规则").push("combat");
            perHitDamageCap = b.comment("""
                    单次伤害上限，作用在「最终打到 Boss 身上的伤害」上（需求定义）。
                    顺序是：先按 vanillaWeaponMultiplier 减伤，再取这个上限。
                    注意：正常原版武器最高约 25.5 点原始伤害，减伤后远低于 20，
                    所以这道上限对它们永远不会生效 —— 它专门兜
                    "原版命名空间但被模组强化"的漏网之鱼（天基屠龙炮之类是模组物品，
                    本来就整类被打成 0 伤害，上限只是第二张网）。""")
                    .defineInRange("perHitDamageCap", 20.0D, 0.0D, 100000.0D);
            bareHandDamage = b.comment("空手每击固定伤害。默认 0.05 → 20 下正好 1 点。")
                    .defineInRange("bareHandDamage", 0.05D, 0.0D, 100.0D);
            vanillaWeaponMultiplier = b.comment("""
                    原版武器伤害倍率。默认 0.047（约 95.3% 减伤）。
                    这个值是按"最好的装备（锋利 V 下界合金剑）打 10 分钟消掉一半血"反推出来的：
                      11 点原始伤害 × 0.047 ≈ 0.517/下 × 1.6 下/秒 ≈ 0.83 DPS
                      → 500 血 ÷ 0.83 ≈ 604 秒 ≈ 10 分钟
                    改成 0.10 就是"减 90%"，半血耗时约 4.7 分钟。""")
                    .defineInRange("vanillaWeaponMultiplier", 0.047D, 0.0D, 1.0D);
            vanillaNamespaces = b.comment("""
                    「原版武器」的命名空间白名单。默认只有 minecraft。
                    只有白名单里的武器能对 Boss 造成伤害，其它一律 0 伤害。""")
                    .defineList("vanillaNamespaces", List.of("minecraft"), o -> o instanceof String);
            overflowMode = b.comment("超出上限时的处理：DISCARD=直接抹除超出部分；PARTIAL=超出部分改为 1 点。")
                    .defineEnum("overflowMode", OverflowMode.DISCARD);
            legitDamageWhitelistEnabled = b.comment("只接受「圆满伤害」（白名单内的伤害类型），其余一律免疫。")
                    .define("legitDamageWhitelistEnabled", true);
            logBlockedDamageTypes = b.comment("""
                    被免疫的伤害类型首次出现时写一条 INFO 日志（含类型 ID 与放行方法）。
                    大型整合包里模组的伤害类型五花八门，靠这条日志能立刻看出
                    "为什么某个模组的武器打不动 Boss"，然后把它加进
                    data/<你的命名空间>/skylfolk/legit_damage.json 的 allowed 列表。
                    同一种类型只记一次，最多记 20 条。""")
                    .define("logBlockedDamageTypes", true);
            immuneKillCommand = b.comment("免疫 /kill 等 generic_kill 秒杀。")
                    .define("immuneKillCommand", true);
            immuneVoidDamage = b.comment("掉出世界时传送回地表而不是受伤。")
                    .define("immuneVoidDamage", true);
            critChance = b.comment("暴击概率（0.10 = 10%）。")
                    .defineInRange("critChance", 0.10D, 0.0D, 1.0D);
            critDamage = b.comment("暴击伤害。").defineInRange("critDamage", 500.0D, 0.0D, 100000.0D);
            critTelegraphTicks = b.comment("暴击前摇（tick）。给玩家 0.4 秒反应时间。")
                    .defineInRange("critTelegraphTicks", 8, 0, 100);
            b.pop();

            b.comment("装备守卫：检测并剥离超标 / 非原版装备").push("gear_guard");
            gearGuardEnabled = b.comment("是否启用装本检测。").define("enabled", true);
            gearScanIntervalTicks = b.comment("扫描间隔（tick）。")
                    .defineInRange("scanIntervalTicks", 10, 1, 200);
            gearScanTargets = b.comment("扫描范围：TARGET_ONLY=只查被 Boss 锁定的玩家；ALL_PLAYERS_IN_RANGE=查范围内所有玩家。")
                    .defineEnum("scanTargets", GearScanTargets.TARGET_ONLY);
            banNonVanillaWeapons = b.comment("禁用「非原版武器」：命名空间不在白名单内的战斗装备视为违规。")
                    .define("banNonVanillaWeapons", true);
            nonVanillaWeaponsOnly = b.comment("""
                    只在"确实是战斗装备"时才套用非原版规则。
                    开启（默认）后，判断标准是：
                      · 主手/副手：物品必须带攻击力加成
                      · 护甲槽：物品必须带护甲值
                    这样 Create 扳手、背包、食物、工具、唱片之类的东西不会被误判。
                    关掉它就退回"任何非原版手持物都违规"的激进模式 —— 在三四百个模组
                    的整合包里会扒光玩家，除非你确实想要那种效果，否则别关。""")
                    .define("nonVanillaWeaponsOnly", true);
            warnBeforeStrip = b.comment("""
                    剥离前的警告次数（宽限）。
                    0 = 检测到就立刻剥离（默认，符合需求）。
                    设为 N 则先警告 N 次，第 N+1 次才真正动手 —— 大整合包里如果担心
                    误判导致玩家丢装备，可以设成 1 或 2。""")
                    .defineInRange("warnBeforeStrip", 0, 0, 10);
            logStrippedNbt = b.comment("""
                    剥离装备时把该物品的完整 SNBT 写进 WARN 日志。
                    万一误判，服主可以照着日志把物品还回去。""")
                    .define("logStrippedNbt", true);
            nonVanillaWhitelist = b.comment("非原版检测的命名空间白名单。")
                    .defineList("nonVanillaWhitelist",
                            List.of("minecraft", "skylfolk", "forge", "curios"),
                            o -> o instanceof String);
            bannedAttackDamageThreshold = b.comment("攻击力阈值。手持物攻击力超过该值视为超标武器（0=关闭该判定）。")
                    .defineInRange("bannedAttackDamageThreshold", 30.0D, 0.0D, 100000.0D);
            gearStripAction = b.comment("""
                    命中后的处理方式：
                      CONFISCATE = 收缴进 Boss 的储物栏，击杀 Boss 后统一掉落（默认）
                      UNEQUIP    = 直接塞回玩家背包
                      DESTROY    = 直接删除
                      DROP       = 掉在玩家脚下
                    默认值 CONFISCATE 的好处是"装备被 Boss 没收了"既符合设定，
                    误判时玩家也能靠击杀 Boss 把东西拿回来。""")
                    .defineEnum("action", GearStripAction.CONFISCATE);
            stashSlots = b.comment("Boss 储物栏的槽位数（仅 CONFISCATE 用）。装满了就把放不下的掉在玩家脚下。")
                    .defineInRange("stashSlots", 54, 1, 108);
            dropStashOnRemove = b.comment("""
                    Boss 被非正常手段移除（管理员清实体等）时，把储物栏里的东西掉出来。
                    区块卸载不会触发掉落 —— 否则物品会掉进未加载的区块里。""")
                    .define("dropStashOnRemove", true);
            gearClearInventoryToo = b.comment("是否连整个背包一起清空。").define("clearInventoryToo", false);
            gearNotifyCooldownTicks = b.comment("同一玩家的提示冷却（tick），避免刷屏。")
                    .defineInRange("notifyCooldownTicks", 40, 0, 1200);
            gearNotifyRadius = b.comment("ALL_PLAYERS_IN_RANGE 模式下的扫描半径（格）。")
                    .defineInRange("notifyRadius", 32.0D, 4.0D, 256.0D);
            b.pop();

            b.comment("低血量指令惩罚").push("punish");
            punishEnabled = b.comment("是否启用。关闭后 Boss 低于阈值时不会执行任何指令。")
                    .define("enabled", true);
            punishLowHealthThreshold = b.comment("触发阈值：血量低于该值时进入狂暴阶段。")
                    .defineInRange("lowHealthThreshold", 50.0D, 0.0D, 100000.0D);
            punishChancePerHit = b.comment("每次受击的触发概率。")
                    .defineInRange("chancePerHit", 0.002D, 0.0D, 1.0D);
            punishChancePerSecond = b.comment("狂暴阶段每秒的额外触发概率。")
                    .defineInRange("chancePerSecond", 0.0005D, 0.0D, 1.0D);
            punishCooldownTicks = b.comment("全局冷却（tick）。默认 1200 = 60 秒。")
                    .defineInRange("cooldownTicks", 1200, 0, 72000);
            punishPerPlayerImmunityTicks = b.comment("同一玩家被惩罚后的免疫窗口（tick）。")
                    .defineInRange("perPlayerImmunityTicks", 600, 0, 72000);
            punishTelegraphTicks = b.comment("前摇（tick）。执行指令前先给玩家警告，避免被当成服务器 bug。")
                    .defineInRange("telegraphTicks", 30, 0, 200);
            punishKick = b.comment("是否把玩家踢出服务器（/kick，权限等级 4）。")
                    .define("kickPlayer", true);
            punishClearInventory = b.comment("是否清空玩家背包（/clear，权限等级 4）。")
                    .define("clearInventory", true);
            punishKickReason = b.comment("踢出理由（显示给被踢玩家）。")
                    .define("kickReason", "\u88ab\u300c\u559c\u6b22\u841d\u8389\u300d\u653e\u9010\u4e86");
            punishExempt = b.comment("豁免玩家名列表（服主/管理员）。")
                    .defineList("punishExempt", List.of(), o -> o instanceof String);
            punishExtraCommands = b.comment("附加指令模板，%player% 会替换为玩家名。留空则只执行 kick + clear。")
                    .defineList("extraCommands", List.of(), o -> o instanceof String);
            logPunish = b.comment("每次执行惩罚都写 WARN 日志，便于服主排查。")
                    .define("logPunish", true);
            b.pop();

            b.comment("移动 / 破坏 / 穿墙").push("movement");
            breakIntervalTicks = b.comment("挖方块的检查间隔（tick）。")
                    .defineInRange("breakIntervalTicks", 40, 1, 1200);
            breakMaxHardness = b.comment("可破坏方块的硬度上限（-1 = 不限）。")
                    .defineInRange("breakMaxHardness", 10.0D, -1.0D, 1000.0D);
            breakBlockEntities = b.comment("是否允许破坏带方块实体的方块（箱子/熔炉等）。")
                    .define("breakBlockEntities", false);
            breakMaxDistance = b.comment("挖方块的最大距离（格）。")
                    .defineInRange("breakMaxDistance", 5.0D, 1.0D, 32.0D);
            phaseDistance = b.comment("穿墙瞬移的最大距离（格）。")
                    .defineInRange("phaseDistance", 8.0D, 1.0D, 64.0D);
            phaseMaxThickness = b.comment("可穿透的最大实体方块厚度（格）。")
                    .defineInRange("phaseMaxThickness", 3, 0, 32);
            phaseCooldownTicks = b.comment("穿墙冷却（tick）。")
                    .defineInRange("phaseCooldownTicks", 60, 0, 7200);
            phaseChargeTicks = b.comment("穿墙前摇（tick）。5 = 0.25 秒，与氪金萝莉的贴脸速度接近。")
                    .defineInRange("phaseChargeTicks", 5, 0, 100);
            stuckTicksBeforePhase = b.comment("被卡住多少 tick 后强制脱困（tick）。")
                    .defineInRange("stuckTicksBeforePhase", 40, 5, 1200);
            b.pop();

            b.comment("嘲讽台词（Boss 是静音的，所以台词是文字不是语音）").push("taunt");
            tauntEnabled = b.comment("总开关。").define("enabled", true);
            tauntAmbientMinTicks = b.comment("随机闲聊间隔下限（tick）。默认 300 = 15 秒。")
                    .defineInRange("ambientIntervalMinTicks", 300, 20, 24000);
            tauntAmbientMaxTicks = b.comment("随机闲聊间隔上限（tick）。默认 800 = 40 秒。")
                    .defineInRange("ambientIntervalMaxTicks", 800, 20, 48000);
            tauntGlobalCooldownTicks = b.comment("任意两句台词之间的最小间隔（tick），防刷屏。")
                    .defineInRange("globalCooldownTicks", 60, 0, 24000);
            tauntRadius = b.comment("台词只发给这个范围内的玩家（格）。")
                    .defineInRange("radius", 32.0D, 4.0D, 256.0D);
            b.comment("按类别单独开关。类别含义见 taunts.json 与 README。").push("categories");
            for (dev.skylfolk.loliboss.taunt.BossTaunts.Category category
                    : dev.skylfolk.loliboss.taunt.BossTaunts.Category.values()) {
                tauntCategoryEnabled.put(category.key(), b.define(category.key(), true));
            }
            b.pop();
            b.pop();

            b.comment("""
                    跨存档魅影 —— 只要你在任意一个存档里召唤过「喜欢萝莉」，
                    之后进入其它存档时，出生点附近会多出一个披着 Boss 皮肤、
                    完全被动、不会攻击任何人的「玩家形态」实体。
                    状态记在 config/skylfolk-haunt.json 里（存档之外），所以能跨存档。""")
                    .push("haunt");
            hauntEnabled = b.comment("总开关。").define("enabled", true);
            hauntRemovable = b.comment("""
                    魅影能不能被打死 / 清除掉。
                    false（默认）：和 Boss 一样不可摧毁，只能看着它。
                    true：普通实体，玩家可以自行清理。""")
                    .define("removable", false);
            hauntSpawnOffsetY = b.comment("在出生点上方多少格生成（格）。")
                    .defineInRange("spawnOffsetY", 1.0D, 0.0D, 64.0D);
            b.pop();

            b.comment("""
                    调教棒 —— 击败 Boss 的特制武器。
                    外形为末地烛，可发射；命中 Boss 即击败它，命中其它目标无任何效果。
                    不需要任何权限，拿到手就能用。""")
                    .push("training_rod");
            rodEnabled = b.comment("是否启用调教棒。").define("enabled", true);
            rodRequiresOp = b.comment("""
                    使用调教棒是否需要管理员权限（等级 2）。默认 false —— 任何人都能直接使用。
                    调解棒本身只能从创造栏或 /give 获得，所以默认不需要再叠一层权限门槛。
                    只有在你把它当成"管理员专属终结技"时才需要打开。""")
                    .define("requiresOp", false);
            rodProjectileSpeed = b.comment("投射物初速度。")
                    .defineInRange("projectileSpeed", 1.6D, 0.1D, 10.0D);
            rodCooldownTicks = b.comment("使用冷却（tick）。")
                    .defineInRange("cooldownTicks", 10, 0, 200);
            b.pop();
        }
    }

    /** 超出单次伤害上限时的处理方式。 */
    public enum OverflowMode {
        /** 直接抹除超出部分（默认）。 */
        DISCARD,
        /** 只要超过上限，就只造成上限伤害，不做额外惩罚。 */
        PARTIAL
    }

    /** 装备扫描范围。 */
    public enum GearScanTargets {
        TARGET_ONLY,
        ALL_PLAYERS_IN_RANGE
    }

    // -------- 带默认值的兜底读取 -------------------------------------------

    public static double d(ForgeConfigSpec.DoubleValue value, double fallback) {
        try {
            return value.get();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static float f(ForgeConfigSpec.DoubleValue value, float fallback) {
        return (float) d(value, fallback);
    }

    public static int i(ForgeConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static boolean b(ForgeConfigSpec.BooleanValue value, boolean fallback) {
        try {
            return value.get();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static <T extends Enum<T>> T e(ForgeConfigSpec.EnumValue<T> value, T fallback) {
        try {
            return value.get();
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static List<? extends String> list(ForgeConfigSpec.ConfigValue<List<? extends String>> value,
                                              List<? extends String> fallback) {
        try {
            List<? extends String> got = value.get();
            return got == null ? fallback : got;
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    public static String s(ForgeConfigSpec.ConfigValue<String> value, String fallback) {
        try {
            String got = value.get();
            return got == null ? fallback : got;
        } catch (RuntimeException ex) {
            return fallback;
        }
    }
}
