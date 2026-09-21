package dev.skylfolk.loliboss.compat;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.data.SkyfolkData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * 数据包重载监听（PLAN §11.2）。
 *
 * <p>把 {@code data/<ns>/skylfolk/*.json} 里的三份规则装进 {@link SkyfolkData}：
 * <ul>
 *   <li>{@code banned_gear.json}</li>
 *   <li>{@code breakable_blocks.json}</li>
 *   <li>{@code legit_damage.json}</li>
 * </ul>
 *
 * <h2>⚠ 两个必须保留的写法（都来自真实事故）</h2>
 *
 * <p><b>1. 绝不能把 Gson 提成静态字段。</b>
 * 静态字段按<b>书写顺序</b>初始化。1.0.0.0 曾经写成：
 * <pre>
 * public static final SkyfolkReloadListener INSTANCE = new SkyfolkReloadListener(); // 先执行
 * private  static final Gson GSON = ...;                                           // 后执行
 * private SkyfolkReloadListener() { super(GSON, "skylfolk"); }                      // 此时 GSON == null
 * </pre>
 * 结果 {@code super(null, ...)} 让父类持有 null Gson，首次资源重载就在
 * {@code GsonHelper.fromJson} 里 NPE，直接把客户端打崩（崩溃报告里
 * {@code Suspected Mods: NONE}，因为栈帧上全是 MC 自己的类）。
 * 现在改成<b>构造函数里内联创建</b> + 静态 Holder 延迟加载，从根上消除顺序依赖。
 *
 * <p><b>2. prepare / apply 必须捕获 Throwable。</b>
 * 原版 {@code SimpleJsonResourceReloadListener.scanDirectory} 只捕获
 * {@code IllegalArgumentException | IOException | JsonParseException}，
 * 其它异常（NPE、别的 RuntimeException，甚至 Error）会一路冒泡把游戏打崩。
 * 这里是别人整合包里几百个模组的环境，一次崩不起。
 */
public final class SkyfolkReloadListener extends SimpleJsonResourceReloadListener {

    /** 数据包目录：data/&lt;ns&gt;/skylfolk/ */
    private static final String DIRECTORY = "skylfolk";

    /**
     * 构造函数里内联创建 Gson —— 不要改成传静态字段。
     *
     * @see SkyfolkReloadListener 顶部的说明
     */
    private SkyfolkReloadListener() {
        super(new GsonBuilder().setLenient().create(), DIRECTORY);
    }

    /** 静态 Holder：延迟初始化，且与 Gson 的初始化顺序彻底解耦。 */
    private static final class Holder {
        private static final SkyfolkReloadListener INSTANCE = new SkyfolkReloadListener();

        private Holder() {
        }
    }

    public static SkyfolkReloadListener get() {
        return Holder.INSTANCE;
    }

    // =====================================================================
    //  异常隔离
    // =====================================================================

    /**
     * 扫描阶段。原版已经按文件捕获了 JSON 解析错误，这里只兜住"其余一切"。
     * 任何失败都退化成"本次跳过全部规则"，绝不影响游戏启动。
     */
    @Override
    protected Map<ResourceLocation, JsonElement> prepare(ResourceManager manager, ProfilerFiller profiler) {
        try {
            return super.prepare(manager, profiler);
        } catch (Throwable t) {
            Skylfolk.LOG.error("[skylfolk] 规则文件扫描失败，本次跳过全部规则（不影响游戏启动）", t);
            return Map.of();
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> objects, ResourceManager manager,
                         ProfilerFiller profiler) {
        try {
            applySafely(objects);
        } catch (Throwable t) {
            Skylfolk.LOG.error("[skylfolk] 规则应用失败，已回退到配置默认值（不影响游戏启动）", t);
            try {
                SkyfolkData.resetToConfigDefaults();
            } catch (Throwable nested) {
                Skylfolk.LOG.error("[skylfolk] 回退到配置默认值时再次失败，本次不加载任何规则", nested);
            }
        }
    }

    private void applySafely(Map<ResourceLocation, JsonElement> objects) {
        // 先回到配置默认值，再让数据包逐条覆盖 —— 这样删掉数据包也能恢复干净状态
        SkyfolkData.resetToConfigDefaults();

        // 排序：模组内置的 skylfolk: 命名空间先处理，其它命名空间后处理（后者覆盖前者）。
        // 不排序的话 Map 迭代顺序不确定，整合包覆盖内置规则时会出现"有时生效有时不生效"。
        List<Map.Entry<ResourceLocation, JsonElement>> entries = new ArrayList<>(objects.entrySet());
        entries.sort(Comparator.comparingInt(entry ->
                Skylfolk.MODID.equals(entry.getKey().getNamespace()) ? 0 : 1));

        int loaded = 0;
        int skipped = 0;
        for (Map.Entry<ResourceLocation, JsonElement> entry : entries) {
            JsonElement json = entry.getValue();
            ResourceLocation key = entry.getKey();
            if (json == null || !json.isJsonObject()) {
                Skylfolk.LOG.warn("[skylfolk] 跳过非对象 JSON：{}", key);
                skipped++;
                continue;
            }
            JsonObject object = json.getAsJsonObject();
            try {
                switch (key.getPath()) {
                    case "banned_gear" -> SkyfolkData.applyGear(object);
                    case "breakable_blocks" -> SkyfolkData.applyBlocks(object);
                    case "legit_damage" -> SkyfolkData.applyDamage(object);
                    case "taunts" -> SkyfolkData.applyTaunts(object);
                    default -> {
                        Skylfolk.LOG.debug("[skylfolk] 未使用的规则文件：{}", key);
                        skipped++;
                        continue;
                    }
                }
                loaded++;
            } catch (Throwable t) {
                // 单份规则坏掉不影响其它两份
                Skylfolk.LOG.error("[skylfolk] 规则文件 {} 应用失败，已跳过该份", key, t);
                skipped++;
            }
        }
        Skylfolk.LOG.info("[skylfolk] 规则重载完成：应用 {} 份，跳过 {} 份", loaded, skipped);
    }
}
