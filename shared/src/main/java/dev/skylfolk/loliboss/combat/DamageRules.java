package dev.skylfolk.loliboss.combat;

import dev.skylfolk.loliboss.config.SkyfolkConfig;
import java.util.List;
import java.util.Locale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * 伤害判定规则（REBALANCE-PLAN §3）。
 *
 * <h2>规则总表</h2>
 * <table>
 *   <tr><th>攻击者主手</th><th>判定</th><th>每击最终伤害</th></tr>
 *   <tr><td>空手</td><td>生效</td><td>固定 0.05（20 下 = 1 点）</td></tr>
 *   <tr><td>原版非武器物品</td><td>与空手同规则</td><td>固定 0.05</td></tr>
 *   <tr><td>原版武器（minecraft + 带攻击力加成）</td><td>生效</td><td>min(原始 × 0.047, 20)</td></tr>
 *   <tr><td>其它任何模组物品</td><td><b>0 伤害</b></td><td>0</td></tr>
 *   <tr><td>无主伤害（岩浆 / 摔落 / /damage 不带 by）</td><td>免疫</td><td>0</td></tr>
 * </table>
 *
 * <h2>⚠️ 上限作用在「最终伤害」上</h2>
 * 按需求定义，顺序是「先减伤、再取上限」。所以对正常原版武器（最高约 25.5 点原始伤害），
 * 上限 20 <b>永远不会咬合</b> —— 它专门用来兜"原版命名空间但被模组强化"的漏网之鱼
 * （例如模组把锋利堆到 XX 级，或给玩家堆了几百点攻击力属性）。
 *
 * <p>模组武器本来就整类被 0 伤害挡掉了，所以「天基屠龙炮」这类东西根本打不出伤害；
 * 上限是第二张网。
 */
public final class DamageRules {

    /** 判定结果种类。 */
    public enum Kind {
        /** 完全免疫。 */
        IMMUNE,
        /** 走空手规则（固定伤害）。 */
        BARE_HAND,
        /** 原版武器，已减伤并取上限。 */
        VANILLA_WEAPON
    }

    /**
     * @param kind        判定种类
     * @param finalDamage 最终应当交给 {@code super.hurt()} 的伤害值
     * @param weapon      攻击者当时的主手物品（仅用于日志与台词）
     */
    public record Result(Kind kind, float finalDamage, ItemStack weapon) {
        public boolean immune() {
            return this.kind == Kind.IMMUNE;
        }
    }

    private static final Result IMMUNE_RESULT =
            new Result(Kind.IMMUNE, 0.0F, ItemStack.EMPTY);

    private DamageRules() {
    }

    // =====================================================================
    //  主入口
    // =====================================================================

    public static Result resolve(DamageSource source, float amount) {
        LivingEntity attacker = attackerOf(source);
        if (attacker == null) {
            // 岩浆 / 摔落 / 虚空 / 爆炸 / /damage 不带 by —— 一律免疫
            return IMMUNE_RESULT;
        }

        ItemStack weapon = attacker.getMainHandItem();

        // ---- 空手 → 固定 0.05（20 下 = 1 点） ----
        if (weapon.isEmpty()) {
            return new Result(Kind.BARE_HAND, bareHandDamage(), weapon);
        }

        // ---- 不是原版命名空间 → 0 伤害 ----
        if (!isVanillaNamespace(weapon)) {
            return new Result(Kind.IMMUNE, 0.0F, weapon);
        }

        // ---- 原版但不是武器（泥土、木棍…）→ 与空手同规则 ----
        if (!isWeapon(weapon)) {
            return new Result(Kind.BARE_HAND, bareHandDamage(), weapon);
        }

        // ---- 原版武器 → 减伤 + 最终上限 ----
        float reduced = amount * vanillaMultiplier();
        float capped = Math.min(reduced, finalCap());
        return new Result(Kind.VANILLA_WEAPON, Math.max(0.0F, capped), weapon);
    }

    /**
     * 找出这次伤害的"该负责的人"。
     *
     * <p>弹射物（箭 / 三叉戟）的 {@code getEntity()} 是射击者，正好是我们想要的；
     * {@code getDirectEntity()} 才是箭本身。
     */
    @Nullable
    public static LivingEntity attackerOf(DamageSource source) {
        Entity causer = source.getEntity();
        if (causer instanceof LivingEntity living) {
            return living;
        }
        Entity direct = source.getDirectEntity();
        if (direct instanceof LivingEntity living) {
            return living;
        }
        return null;
    }

    // =====================================================================
    //  判定细节
    // =====================================================================

    /** 物品命名空间是否在白名单里（默认只有 {@code minecraft}）。 */
    public static boolean isVanillaNamespace(ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null) {
            return false;
        }
        String namespace = id.getNamespace().toLowerCase(Locale.ROOT);
        for (String allowed : vanillaNamespaces()) {
            if (allowed.equalsIgnoreCase(namespace)) {
                return true;
            }
        }
        return false;
    }

    /** 物品是否"算武器"：主手属性里带正的攻击力加成。 */
    public static boolean isWeapon(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        try {
            var modifiers = stack.getAttributeModifiers(EquipmentSlot.MAINHAND);
            for (var entry : modifiers.entries()) {
                Attribute attribute = entry.getKey();
                AttributeModifier modifier = entry.getValue();
                if (attribute == Attributes.ATTACK_DAMAGE && modifier.getAmount() > 0.0D) {
                    return true;
                }
            }
        } catch (RuntimeException ex) {
            // 某些模组物品取属性会炸 —— 保守当作"不是武器"，走空手规则
            return false;
        }
        return false;
    }

    // =====================================================================
    //  配置读取
    // =====================================================================

    /** 空手每击固定伤害。默认 0.05 → 20 下正好 1 点。 */
    public static float bareHandDamage() {
        return SkyfolkConfig.f(SkyfolkConfig.COMMON.bareHandDamage, 0.05F);
    }

    /** 原版武器伤害倍率。默认 0.047（约 95.3% 减伤）。 */
    public static float vanillaMultiplier() {
        return SkyfolkConfig.f(SkyfolkConfig.COMMON.vanillaWeaponMultiplier, 0.047F);
    }

    /** 单次最终伤害上限。默认 20。 */
    public static float finalCap() {
        return SkyfolkConfig.f(SkyfolkConfig.COMMON.perHitDamageCap, 20.0F);
    }

    public static List<? extends String> vanillaNamespaces() {
        return SkyfolkConfig.list(SkyfolkConfig.COMMON.vanillaNamespaces, List.of("minecraft"));
    }
}
