package dev.skylfolk.loliboss.combat;

/**
 * 一次伤害判定的结论。
 *
 * @param kind   ALLOW=原样放行；CAP=钳制到 {@link #amount}；DENY=完全免伤
 * @param amount 仅当 {@code kind == CAP} 时有效
 */
public record DamageDecision(Kind kind, float amount) {

    public enum Kind {
        ALLOW,
        CAP,
        DENY
    }

    public static final DamageDecision ALLOW = new DamageDecision(Kind.ALLOW, 0.0F);

    public static DamageDecision deny() {
        return new DamageDecision(Kind.DENY, 0.0F);
    }

    public static DamageDecision cap(float cappedAmount) {
        return new DamageDecision(Kind.CAP, cappedAmount);
    }
}
