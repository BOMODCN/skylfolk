package dev.skylfolk.loliboss.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.block.BlockBreakPolicy;
import dev.skylfolk.loliboss.combat.LegitDamageSet;
import dev.skylfolk.loliboss.gear.GearRuleSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * 数据包加载结果的全局持有者。
 *
 * <p>三份规则文件都放在 {@code data/<ns>/skylfolk/} 下：
 * <ul>
 *   <li>{@code banned_gear.json} —— 装备禁用规则</li>
 *   <li>{@code breakable_blocks.json} —— 可破坏方块策略</li>
 *   <li>{@code legit_damage.json} —— 「圆满伤害」名单</li>
 * </ul>
 * 整合包作者可以覆盖任意一份，不用改代码、不用重新编译。
 */
public final class SkyfolkData {

    private static volatile GearRuleSet gearRules = GearRuleSet.defaults();
    private static volatile BlockBreakPolicy blockPolicy = BlockBreakPolicy.defaults();

    private SkyfolkData() {
    }

    public static GearRuleSet gearRules() {
        return gearRules;
    }

    public static BlockBreakPolicy blockPolicy() {
        return blockPolicy;
    }

    /** 按数据包内容刷新装备规则。 */
    public static void applyGear(JsonObject json) {
        gearRules = GearRuleSet.parse(json);
        Skylfolk.LOG.info("[skylfolk] 已加载装备禁用规则：{} 条，非原版检测={}",
                gearRules.size(), gearRules.nonVanillaEnabled());
    }

    /** 按数据包内容刷新方块破坏策略。 */
    public static void applyBlocks(JsonObject json) {
        blockPolicy = BlockBreakPolicy.parse(json);
        Skylfolk.LOG.info("[skylfolk] 已加载可破坏方块策略：黑名单 {} 条",
                blockPolicy.blacklist().size());
    }

    /** 按数据包内容刷新「圆满伤害」名单。 */
    public static void applyDamage(JsonObject json) {
        Set<ResourceLocation> allowed = readIds(json, "allowed");
        Set<ResourceLocation> denied = readIds(json, "denied");
        if (allowed.isEmpty() && denied.isEmpty()) {
            LegitDamageSet.resetToDefaults();
            return;
        }
        LegitDamageSet.apply(allowed, denied);
        Skylfolk.LOG.info("[skylfolk] 已加载圆满伤害名单：白 {} / 黑 {}",
                LegitDamageSet.allowed().size(), LegitDamageSet.denied().size());
    }

    private static Set<ResourceLocation> readIds(JsonObject json, String key) {
        Set<ResourceLocation> out = new LinkedHashSet<>();
        if (!json.has(key)) {
            return out;
        }
        JsonArray array = json.getAsJsonArray(key);
        for (JsonElement element : array) {
            try {
                out.add(new ResourceLocation(element.getAsString()));
            } catch (RuntimeException ex) {
                Skylfolk.LOG.warn("[skylfolk] 非法的伤害类型 ID：{}", element);
            }
        }
        return out;
    }

    /** 按数据包内容刷新台词库。 */
    public static void applyTaunts(JsonObject json) {
        dev.skylfolk.loliboss.taunt.BossTaunts.apply(json);
    }

    /** 配置重载 / 数据包缺失时回到配置默认值。 */
    public static void resetToConfigDefaults() {
        gearRules = GearRuleSet.fromConfig();
        blockPolicy = BlockBreakPolicy.fromConfig();
        LegitDamageSet.resetToDefaults();
        dev.skylfolk.loliboss.summon.BossConverter.invalidateCache();
        dev.skylfolk.loliboss.taunt.BossTaunts.resetToDefaults();
    }
}
