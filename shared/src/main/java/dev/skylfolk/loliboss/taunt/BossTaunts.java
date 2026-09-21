package dev.skylfolk.loliboss.taunt;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skylfolk.loliboss.Skylfolk;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.util.RandomSource;

/**
 * 台词库（REBALANCE-PLAN §5）。
 *
 * <p>Boss 是完全静音的，所以这里的"台词"是**文字**不是语音。
 *
 * <p>默认台词写死在代码里（保证开箱即用），可通过数据包
 * {@code data/<ns>/skylfolk/taunts.json} 整体覆盖：
 * <pre>
 * {
 *   "ambient":  ["你就这点力气？", "再来。"],
 *   "immune":   ["那把玩具对我没用。"],
 *   "damaged":  ["……痒。"]
 * }
 * </pre>
 * 覆盖顺序与其它规则文件一致：内置 {@code skylfolk:} 先加载，其它命名空间后加载覆盖。
 */
public final class BossTaunts {

    /** 台词触发类别。 */
    public enum Category {
        /** 被召唤 / 命名牌转化。 */
        SUMMON("summon"),
        /** 有目标时的随机闲聊。 */
        AMBIENT("ambient"),
        /** 用非白名单武器攻击（0 伤害）。 */
        IMMUNE("immune"),
        /** 受到有效伤害。 */
        DAMAGED("damaged"),
        /** 保护期内用调教棒打它。 */
        PROTECTED("protected"),
        /** 满 15 分钟、回满血那一刻。 */
        UNLOCKED("unlocked"),
        /** 血量首次跌破 50%。 */
        HALF_HEALTH("half_health"),
        /** 击杀玩家。 */
        KILL_PLAYER("kill_player"),
        /** 指令惩罚前摇。 */
        PUNISH("punish"),
        /** 被调教棒击败。 */
        DEFEATED("defeated"),
        /** 储物栏满。 */
        STASH_FULL("stash_full"),
        /** 保护期结束回满血。 */
        FULL_HEAL("full_heal");

        private final String key;

        Category(String key) {
            this.key = key;
        }

        public String key() {
            return this.key;
        }

        public String langKey() {
            return "taunt.skylfolk." + this.key;
        }

        public static Optional<Category> byKey(String key) {
            for (Category category : values()) {
                if (category.key.equalsIgnoreCase(key)) {
                    return Optional.of(category);
                }
            }
            return Optional.empty();
        }
    }

    private static volatile Map<Category, List<String>> taunts = defaults();

    private BossTaunts() {
    }

    /** 随机挑一句；该类别没有台词时返回空。 */
    public static Optional<String> pick(Category category, RandomSource random) {
        List<String> lines = taunts.get(category);
        if (lines == null || lines.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(lines.get(random.nextInt(lines.size())));
    }

    public static List<String> lines(Category category) {
        return taunts.getOrDefault(category, List.of());
    }

    public static int totalCount() {
        int total = 0;
        for (List<String> lines : taunts.values()) {
            total += lines.size();
        }
        return total;
    }

    // =====================================================================
    //  默认台词
    // =====================================================================

    private static Map<Category, List<String>> defaults() {
        Map<Category, List<String>> map = new EnumMap<>(Category.class);
        map.put(Category.SUMMON, List.of(
                "又有人来送死了。",
                "天穹之上，也轮得到你撒野？",
                "你身上的味道……很弱。",
                "抬头看看，我在这儿。",
                "这一场，你不会喜欢结局的。"));
        map.put(Category.AMBIENT, List.of(
                "你就这点力气？",
                "再快一点，我快睡着了。",
                "跑啊，怎么不跑了？",
                "墙挡不住我，你也一样。",
                "我已经记住你的味道了。",
                "别停，停下来就没意思了。",
                "你以为躲起来我就找不到你？",
                "这一刀，你练了多久？"));
        map.put(Category.IMMUNE, List.of(
                "那把玩具对我没用。",
                "拿别人的东西来对付我？",
                "你的武器，我收下了。",
                "不够格。",
                "这就是你压箱底的家伙？"));
        map.put(Category.DAMAGED, List.of(
                "……痒。",
                "有点意思。",
                "继续，我还没热身。",
                "你打疼我了吗？",
                "就这？"));
        map.put(Category.PROTECTED, List.of(
                "时候未到。",
                "现在动我，你还不够格。",
                "再等等吧。",
                "你以为那根棒子随时都管用？"));
        map.put(Category.UNLOCKED, List.of(
                "时辰到了。来吧。",
                "现在，你可以试着杀我了。",
                "好戏开场。",
                "我等你很久了。"));
        map.put(Category.HALF_HEALTH, List.of(
                "哦？有点意思。",
                "你居然能把我逼到这一步。",
                "不错，但还不够。",
                "接下来，我不会再留手了。"));
        map.put(Category.KILL_PLAYER, List.of(
                "下一个。",
                "太弱了。",
                "躺好，别乱动。",
                "这就是你的极限？"));
        map.put(Category.PUNISH, List.of(
                "你不配站在这里。",
                "我改主意了。",
                "滚出去。",
                "这是给你的教训。"));
        map.put(Category.DEFEATED, List.of(
                "原来……是这样啊。",
                "……有点意外。",
                "记住这一刻。",
                "下一次，不会这么容易了。"));
        map.put(Category.STASH_FULL, List.of(
                "拿不下了，先放你这。",
                "东西太多了，回头再收。"));
        map.put(Category.FULL_HEAL, List.of(
                "我恢复了。",
                "刚才那点伤，不算什么。"));
        return Map.copyOf(map);
    }

    // =====================================================================
    //  数据包覆盖
    // =====================================================================

    /** 配置重载 / 数据包缺失时回到内置默认。 */
    public static void resetToDefaults() {
        taunts = defaults();
    }

    /** 解析数据包 JSON。解析失败只记警告并保留上一份。 */
    public static void apply(JsonObject root) {
        try {
            Map<Category, List<String>> map = new EnumMap<>(Category.class);
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                String key = entry.getKey();
                if (key.startsWith("_")) {
                    continue;   // 注释字段
                }
                Optional<Category> category = Category.byKey(key.toLowerCase(Locale.ROOT));
                if (category.isEmpty()) {
                    Skylfolk.LOG.warn("[skylfolk] taunts.json 里有未知的台词类别：{}", key);
                    continue;
                }
                JsonElement value = entry.getValue();
                List<String> lines = new ArrayList<>();
                if (value.isJsonArray()) {
                    JsonArray array = value.getAsJsonArray();
                    for (JsonElement line : array) {
                        String text = line.getAsString();
                        if (!text.isBlank()) {
                            lines.add(text);
                        }
                    }
                } else if (value.isJsonPrimitive()) {
                    String text = value.getAsString();
                    if (!text.isBlank()) {
                        lines.add(text);
                    }
                }
                if (!lines.isEmpty()) {
                    map.put(category.get(), List.copyOf(lines));
                }
            }
            if (map.isEmpty()) {
                Skylfolk.LOG.warn("[skylfolk] taunts.json 没有解析出任何台词，保留上一份");
                return;
            }
            // 未在数据包里出现的类别，沿用内置默认，避免"只覆盖了一类，其它类别全哑"
            Map<Category, List<String>> fallback = defaults();
            for (Category category : Category.values()) {
                map.putIfAbsent(category, fallback.getOrDefault(category, List.of()));
            }
            taunts = Map.copyOf(map);
            Skylfolk.LOG.info("[skylfolk] 已加载台词 {} 句（{} 类）", totalCount(), taunts.size());
        } catch (RuntimeException ex) {
            Skylfolk.LOG.warn("[skylfolk] taunts.json 解析失败，沿用上一份", ex);
        }
    }
}
