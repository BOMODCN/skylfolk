package dev.skylfolk.loliboss.block;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skylfolk.loliboss.Skylfolk;
import dev.skylfolk.loliboss.config.SkyfolkConfig;
import dev.skylfolk.loliboss.gear.GearMatcher;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 可破坏方块策略（需求 R-07 / R-26）。
 *
 * <p>默认黑名单覆盖所有"不该被 Boss 拆掉"的方块；硬度上限默认 10，
 * 因此黑曜石需要显式放宽才会被拆。
 */
public final class BlockBreakPolicy {

    private static final Set<String> DEFAULT_BLACKLIST = Set.of(
            "minecraft:bedrock",
            "minecraft:barrier",
            "minecraft:light",
            "minecraft:structure_void",
            "minecraft:structure_block",
            "minecraft:jigsaw",
            "minecraft:command_block",
            "minecraft:chain_command_block",
            "minecraft:repeating_command_block",
            "minecraft:end_portal",
            "minecraft:end_portal_frame",
            "minecraft:end_gateway",
            "minecraft:nether_portal",
            "minecraft:reinforced_deepslate",
            "minecraft:respawn_anchor",
            "minecraft:budding_amethyst",
            "minecraft:spawner",
            "minecraft:beacon",
            "minecraft:conduit");

    private final Set<ResourceLocation> blacklist;
    private final double maxHardness;
    private final boolean allowBlockEntities;

    public BlockBreakPolicy(Set<ResourceLocation> blacklist, double maxHardness, boolean allowBlockEntities) {
        this.blacklist = Set.copyOf(blacklist);
        this.maxHardness = maxHardness;
        this.allowBlockEntities = allowBlockEntities;
    }

    public Set<ResourceLocation> blacklist() {
        return this.blacklist;
    }

    /** 该方块是否允许被 Boss 破坏。 */
    public boolean allows(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.BLOCKS.getKey(state.getBlock());
        if (id != null && this.blacklist.contains(id)) {
            return false;
        }
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0.0F) {
            // 原版语义：负硬度 = 不可破坏
            return false;
        }
        if (this.maxHardness >= 0.0D && hardness > this.maxHardness) {
            return false;
        }
        return this.allowBlockEntities || !state.hasBlockEntity();
    }

    // =====================================================================
    //  默认值 / 配置 / 数据包
    // =====================================================================

    public static BlockBreakPolicy defaults() {
        Set<ResourceLocation> blacklist = new LinkedHashSet<>();
        for (String raw : DEFAULT_BLACKLIST) {
            ResourceLocation id = GearMatcher.parseId(raw);
            if (id != null) {
                blacklist.add(id);
            }
        }
        return new BlockBreakPolicy(blacklist, 10.0D, false);
    }

    public static BlockBreakPolicy fromConfig() {
        return new BlockBreakPolicy(
                defaults().blacklist,
                SkyfolkConfig.d(SkyfolkConfig.COMMON.breakMaxHardness, 10.0D),
                SkyfolkConfig.b(SkyfolkConfig.COMMON.breakBlockEntities, false));
    }

    public static BlockBreakPolicy parse(JsonObject root) {
        BlockBreakPolicy fallback = fromConfig();
        try {
            Set<ResourceLocation> blacklist = new LinkedHashSet<>(fallback.blacklist);
            if (root.has("blacklist")) {
                blacklist.clear();
                JsonArray array = root.getAsJsonArray("blacklist");
                for (JsonElement element : array) {
                    ResourceLocation id = GearMatcher.parseId(element.getAsString());
                    if (id != null) {
                        blacklist.add(id);
                    }
                }
            }
            double maxHardness = root.has("maxHardness")
                    ? root.get("maxHardness").getAsDouble() : fallback.maxHardness;
            boolean blockEntities = root.has("allowBlockEntities")
                    ? root.get("allowBlockEntities").getAsBoolean() : fallback.allowBlockEntities;
            return new BlockBreakPolicy(blacklist, maxHardness, blockEntities);
        } catch (RuntimeException ex) {
            Skylfolk.LOG.warn("[skylfolk] breakable_blocks.json 解析失败，沿用上一份策略", ex);
            return fallback;
        }
    }
}
