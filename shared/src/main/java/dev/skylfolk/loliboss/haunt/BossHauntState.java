package dev.skylfolk.loliboss.haunt;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skylfolk.loliboss.Skylfolk;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * 跨存档状态（"魅影"机制，REBALANCE 后续需求）。
 *
 * <p>需求：只要在<b>任意一个存档</b>里召唤过 Boss，之后进入其它存档时，
 * 出生点附近会多出一个披着 Boss 皮肤、完全被动的「玩家形态」实体。
 *
 * <p>要做到跨存档，状态就不能存在任何单个世界的 level.dat 里，
 * 而是写在 {@code config/skylfolk-haunt.json}（游戏目录下，与存档无关）：
 * <pre>
 * {
 *   "haunted": true,                      // 是否曾经召唤过 Boss
 *   "shadesSpawnedIn": ["world", "newworld"]   // 已经生成过魅影的存档名
 * }
 * </pre>
 * 每个存档只生成一次 —— 靠 {@code shadesSpawnedIn} 记录。
 */
public final class BossHauntState {

    private static final String FILE_NAME = "skylfolk-haunt.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static boolean loaded;
    private static boolean haunted;
    private static final Set<String> shadesSpawnedIn = new LinkedHashSet<>();

    private BossHauntState() {
    }

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    // =====================================================================
    //  读写
    // =====================================================================

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = file();
        if (!Files.exists(path)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject root = GSON.fromJson(reader, JsonObject.class);
            if (root == null) {
                return;
            }
            haunted = root.has("haunted") && root.get("haunted").getAsBoolean();
            shadesSpawnedIn.clear();
            if (root.has("shadesSpawnedIn")) {
                JsonArray array = root.getAsJsonArray("shadesSpawnedIn");
                for (JsonElement element : array) {
                    shadesSpawnedIn.add(element.getAsString());
                }
            }
            Skylfolk.LOG.info("[skylfolk] 跨存档状态已读取：haunted={}，已生成魅影的存档 {} 个",
                    haunted, shadesSpawnedIn.size());
        } catch (IOException | RuntimeException ex) {
            Skylfolk.LOG.warn("[skylfolk] 读取 {} 失败，按未召唤处理", FILE_NAME, ex);
        }
    }

    public static synchronized void save() {
        JsonObject root = new JsonObject();
        root.addProperty("_comment",
                "只要 haunted 为 true，进入任何尚未生成过魅影的存档时都会在出生点附近生成一个披着 Boss 皮的被动实体。");
        root.addProperty("haunted", haunted);
        JsonArray array = new JsonArray();
        for (String world : shadesSpawnedIn) {
            array.add(world);
        }
        root.add("shadesSpawnedIn", array);

        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException ex) {
            Skylfolk.LOG.warn("[skylfolk] 写入 {} 失败", FILE_NAME, ex);
        }
    }

    // =====================================================================
    //  查询与标记
    // =====================================================================

    public static synchronized boolean isHaunted() {
        load();
        return haunted;
    }

    /** Boss 被召唤时调用：从此"缠上"这个玩家的所有存档。 */
    public static synchronized void markHaunted() {
        load();
        if (haunted) {
            return;
        }
        haunted = true;
        save();
        Skylfolk.LOG.info("[skylfolk] 已记录「喜欢萝莉」被召唤过 —— 之后进入其它存档会生成魅影");
    }

    /** 这个存档是否还需要生成魅影。 */
    public static synchronized boolean shouldSpawnShade(String worldName) {
        load();
        return haunted && worldName != null && !shadesSpawnedIn.contains(worldName);
    }

    public static synchronized void markShadeSpawned(String worldName) {
        load();
        if (worldName == null || !shadesSpawnedIn.add(worldName)) {
            return;
        }
        save();
        Skylfolk.LOG.info("[skylfolk] 已在存档「{}」生成魅影", worldName);
    }

    /** 调试指令用：清空跨存档状态。 */
    public static synchronized void reset() {
        load();
        haunted = false;
        shadesSpawnedIn.clear();
        save();
    }

    public static synchronized String describe() {
        load();
        return "haunted=" + haunted + "，已生成魅影的存档=" + shadesSpawnedIn;
    }
}
