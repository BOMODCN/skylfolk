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
 * 数据包重载监听（1.21.1 版，与 1.20.1 完全同构）。
 *
 * <p>差异只在于物品标签目录改名（{@code tags/items} → {@code tags/item}），
 * 那属于资源文件层面，与这段代码无关。
 *
 * <p><b>⚠ 两处写法不要动：</b>Gson 必须在构造函数里内联创建（静态字段的初始化顺序
 * 会让 {@code super()} 拿到 null，1.0.0.0 就是因为这个崩的）；prepare/apply 必须
 * 捕获 Throwable（原版只捕获 JSON 解析类异常，其余会崩游戏）。
 */
public final class SkyfolkReloadListener extends SimpleJsonResourceReloadListener {

    private static final String DIRECTORY = "skylfolk";

    private SkyfolkReloadListener() {
        super(new GsonBuilder().setLenient().create(), DIRECTORY);
    }

    private static final class Holder {
        private static final SkyfolkReloadListener INSTANCE = new SkyfolkReloadListener();

        private Holder() {
        }
    }

    public static SkyfolkReloadListener get() {
        return Holder.INSTANCE;
    }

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
        SkyfolkData.resetToConfigDefaults();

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
                Skylfolk.LOG.error("[skylfolk] 规则文件 {} 应用失败，已跳过该份", key, t);
                skipped++;
            }
        }
        Skylfolk.LOG.info("[skylfolk] 规则重载完成：应用 {} 份，跳过 {} 份", loaded, skipped);
    }
}
