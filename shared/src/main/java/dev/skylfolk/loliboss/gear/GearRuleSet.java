package dev.skylfolk.loliboss.gear;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * 装备禁用规则集（需求 R-24）。
 *
 * <p>默认规则全部是"启发式"的（命名空间 + 攻击力阈值 + 非原版兜底），
 * 因为「无尽贪婪 / 龙之研究 / 真-买」在 1.20.1 / 1.21.1 未必存在或有移植版；
 * 整合包作者可以通过数据包 {@code data/<ns>/skylfolk/banned_gear.json} 精确覆盖。
 */
public final class GearRuleSet {

    /** 常见超模模组的命名空间，作为开箱即用的默认值。 */
    private static final Set<String> DEFAULT_BANNED_NAMESPACES = Set.of(
            "avaritia",             // 无尽贪婪
            "avaritianeo",
            "draconicevolution",    // 龙之研究
            "mekanism",             // 通用机械（MekaSuit）
            "projecte",             // 等价交换
            "tconstruct",           // 匠魂
            "enigmaticlegacy",      // 神秘遗物
            "iceandfire",           // 冰火传说
            "cataclysm",            // 灾变
            "apotheosis",           // 神化
            "justdirethings",
            "powah",
            "immersiveengineering",
            "botania",              // 植物魔法（泰拉断裂者）
            "aether",
            "twilightforest",
            "evilcraft",
            "spectrum",
            "artifacts",
            "simplyswords",
            "epicfight");

    /** 默认按显示名关键字禁用（覆盖无命名空间信息或整合包改名的情况）。 */
    private static final List<String> DEFAULT_BANNED_NAME_KEYWORDS = List.of(
            "\u65e0\u5c3d",      // 无尽
            "infinity",
            "infinit",
            "\u781d\u677f",      // 砧板
            "\u771f-\u4e70",     // 真-买
            "draconic",
            "chaos",
            "\u6cf0\u62c9",      // 泰拉
            "creative");

    private static final GearRule DAMAGE_RULE = GearRule.damage(0.0D, "\u8d85\u6807\u6b66\u5668");
    private static final GearRule NON_VANILLA_RULE = GearRule.nonVanilla("\u975e\u539f\u7248\u88c5\u5907");

    private final List<GearRule> rules;
    private final boolean nonVanillaEnabled;
    private final boolean nonVanillaWeaponsOnly;
    private final Set<String> nonVanillaWhitelist;
    private final double attackDamageThreshold;

    public GearRuleSet(List<GearRule> rules, boolean nonVanillaEnabled, boolean nonVanillaWeaponsOnly,
                       Set<String> nonVanillaWhitelist, double attackDamageThreshold) {
        this.rules = List.copyOf(rules);
        this.nonVanillaEnabled = nonVanillaEnabled;
        this.nonVanillaWeaponsOnly = nonVanillaWeaponsOnly;
        this.nonVanillaWhitelist = Set.copyOf(nonVanillaWhitelist);
        this.attackDamageThreshold = attackDamageThreshold;
    }

    // =====================================================================
    //  匹配
    // =====================================================================

    /** 默认按主手判定。 */
    public Optional<GearRule> match(ItemStack stack) {
        return this.match(stack, EquipmentSlot.MAINHAND);
    }

    /**
     * 该物品是否违规；返回命中的规则。
     *
     * @param slot 物品所在的槽位 —— 非原版规则的"是否战斗装备"判定需要它
     */
    public Optional<GearRule> match(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        for (GearRule rule : this.rules) {
            if (rule.matches(stack)) {
                return Optional.of(rule);
            }
        }
        if (this.attackDamageThreshold > 0.0D
                && GearMatcher.attackDamageOf(stack) >= this.attackDamageThreshold) {
            return Optional.of(GearRule.damage(this.attackDamageThreshold, DAMAGE_RULE.describe()));
        }
        if (this.nonVanillaEnabled
                && !this.nonVanillaWhitelist.contains(GearMatcher.namespaceOf(stack))
                && (!this.nonVanillaWeaponsOnly || GearMatcher.isCombatGear(stack, slot))) {
            return Optional.of(NON_VANILLA_RULE);
        }
        return Optional.empty();
    }

    public int size() {
        return this.rules.size();
    }

    public boolean nonVanillaEnabled() {
        return this.nonVanillaEnabled;
    }

    public boolean nonVanillaWeaponsOnly() {
        return this.nonVanillaWeaponsOnly;
    }

    public Set<String> nonVanillaWhitelist() {
        return this.nonVanillaWhitelist;
    }

    public double attackDamageThreshold() {
        return this.attackDamageThreshold;
    }

    // =====================================================================
    //  默认值 / 配置 / 数据包
    // =====================================================================

    public static GearRuleSet defaults() {
        List<GearRule> rules = new ArrayList<>();
        rules.add(GearRule.namespace(DEFAULT_BANNED_NAMESPACES, "\u8d85\u6a21\u6a21\u7ec4\u88c5\u5907"));
        rules.add(GearRule.names((List<String>) DEFAULT_BANNED_NAME_KEYWORDS, "\u540d\u79f0\u547d\u4e2d\u7981\u7528\u5173\u952e\u5b57"));
        return new GearRuleSet(rules, true, true,
                Set.of("minecraft", "skylfolk", "forge", "curios"), 30.0D);
    }

    /** 用配置里的开关覆盖默认值。 */
    public static GearRuleSet fromConfig() {
        GearRuleSet base = defaults();
        Set<String> whitelist = new LinkedHashSet<>();
        for (String ns : SkyfolkConfig.list(SkyfolkConfig.COMMON.nonVanillaWhitelist,
                List.of("minecraft", "skylfolk", "forge", "curios"))) {
            whitelist.add(ns.toLowerCase(Locale.ROOT));
        }
        boolean nonVanilla = SkyfolkConfig.b(SkyfolkConfig.COMMON.banNonVanillaWeapons, true);
        boolean weaponsOnly = SkyfolkConfig.b(SkyfolkConfig.COMMON.nonVanillaWeaponsOnly, true);
        double threshold = SkyfolkConfig.d(SkyfolkConfig.COMMON.bannedAttackDamageThreshold, 30.0D);
        return new GearRuleSet(base.rules, nonVanilla, weaponsOnly, whitelist, threshold);
    }

    /**
     * 解析数据包 JSON。格式见 PLAN §7.3。
     *
     * <p>解析失败只记警告并保留上一份规则，绝不让服务器崩在数据包上。
     */
    public static GearRuleSet parse(JsonObject root) {
        GearRuleSet fallback = fromConfig();
        try {
            List<GearRule> rules = new ArrayList<>();
            if (root.has("rules")) {
                for (JsonElement element : root.getAsJsonArray("rules")) {
                    JsonObject rule = element.getAsJsonObject();
                    String type = rule.get("type").getAsString().toLowerCase(Locale.ROOT);
                    switch (type) {
                        case "namespace" -> rules.add(GearRule.namespace(
                                toStringSet(rule.getAsJsonArray("values")), "\u8d85\u6a21\u6a21\u7ec4\u88c5\u5907"));
                        case "item" -> rules.add(GearRule.items(
                                toIdSet(rule.getAsJsonArray("values")), "\u7981\u7528\u7269\u54c1"));
                        case "tag" -> rules.add(GearRule.tags(
                                toIdSet(rule.getAsJsonArray("values")), "\u7981\u7528\u6807\u7b7e"));
                        case "name" -> rules.add(GearRule.names(
                                toLowerList(rule.getAsJsonArray("contains")), "\u540d\u79f0\u547d\u4e2d\u7981\u7528\u5173\u952e\u5b57"));
                        case "damage" -> rules.add(GearRule.damage(
                                rule.get("minAttackDamage").getAsDouble(), "\u8d85\u6807\u6b66\u5668"));
                        default -> Skylfolk.LOG.warn("[skylfolk] 未知的装备规则类型：{}", type);
                    }
                }
            }
            if (rules.isEmpty()) {
                rules = fallback.rules;
            }

            boolean nonVanilla = fallback.nonVanillaEnabled;
            boolean weaponsOnly = fallback.nonVanillaWeaponsOnly;
            Set<String> whitelist = fallback.nonVanillaWhitelist;
            double threshold = fallback.attackDamageThreshold;
            if (root.has("nonVanilla")) {
                JsonObject nv = root.getAsJsonObject("nonVanilla");
                if (nv.has("enabled")) {
                    nonVanilla = nv.get("enabled").getAsBoolean();
                }
                if (nv.has("weaponsOnly")) {
                    weaponsOnly = nv.get("weaponsOnly").getAsBoolean();
                }
                if (nv.has("whitelist")) {
                    whitelist = toStringSet(nv.getAsJsonArray("whitelist"));
                }
            }
            if (root.has("attackDamageThreshold")) {
                threshold = root.get("attackDamageThreshold").getAsDouble();
            }
            return new GearRuleSet(rules, nonVanilla, weaponsOnly, whitelist, threshold);
        } catch (RuntimeException ex) {
            Skylfolk.LOG.warn("[skylfolk] banned_gear.json 解析失败，沿用上一份规则", ex);
            return fallback;
        }
    }

    private static Set<String> toStringSet(JsonArray array) {
        Set<String> out = new LinkedHashSet<>();
        if (array == null) {
            return out;
        }
        for (JsonElement element : array) {
            out.add(element.getAsString().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    private static Set<ResourceLocation> toIdSet(JsonArray array) {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        if (array == null) {
            return out;
        }
        for (JsonElement element : array) {
            ResourceLocation id = GearMatcher.parseId(element.getAsString());
            if (id != null) {
                out.add(id);
            }
        }
        return out;
    }

    private static List<String> toLowerList(JsonArray array) {
        List<String> out = new ArrayList<>();
        if (array == null) {
            return out;
        }
        for (JsonElement element : array) {
            out.add(element.getAsString().toLowerCase(Locale.ROOT));
        }
        return out;
    }
}
