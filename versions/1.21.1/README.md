# 1.21.1 子工程 —— 状态与移植说明

## 当前状态

**源码已按 `PLAN.md` §15 的移植清单写好，但尚未编译验证。**

原因：开发这一版的机器没有外网，`~/.gradle` 缓存里也只有 1.20.1 与 1.16.5 的
ForgeGradle 制品，`net.minecraftforge:forge:1.21.1-*` 拿不到，本地无法执行 build。

`settings.gradle` 里 `include 'versions:1.21.1'` 目前是**注释掉**的，
这样 `gradlew build` 不会因为拉不到 1.21.1 依赖而失败。

## 联网后的构建步骤

1. 在根 `gradle.properties` 里补上（版本号以 https://files.minecraftforge.net 为准）：

   ```properties
   minecraft_version_1211=1.21.1
   forge_version_1211=52.0.1
   mapping_version_1211=1.21.1
   ```

2. 打开 `settings.gradle` 里的这一行：

   ```groovy
   include 'versions:1.21.1'
   ```

3. 构建：

   ```powershell
   .\gradlew :versions:1.21.1:build
   ```

   首次构建要重新反编译 Minecraft，10~30 分钟属正常。

## 已按 PLAN §15 处理的差异点

| 检查点 | 1.20.1 | 1.21.1 的处理 | 位置 |
| --- | --- | --- | --- |
| P-01 Java | 17 | 21（toolchain） | `build.gradle` |
| P-03 `ResourceLocation` | `new ResourceLocation(ns, path)` | `ResourceLocation.fromNamespaceAndPath` | `compat/Compat.java` |
| P-04 网络 | `SimpleChannel` | `RegisterPayloadHandlersEvent` + `CustomPacketPayload` + `StreamCodec` | **已作废**：网络层已随 BossHudOverlay / 调试棒一起整个删除，本模组不再使用任何自定义网络包 |
| P-05 受伤事件 | `LivingHurtEvent` | `LivingIncomingDamageEvent` | **已规避**：Boss 覆写 `LivingEntity#hurt`，不订阅伤害事件 |
| P-08 刷怪蛋 | `ForgeSpawnEggItem` | 同名类，若已移除则按注释里的方案替换 | `compat/Compat.java` |
| P-09 `pack.mcmeta` | `pack_format: 15` | `pack_format: 34` | `src/main/resources/pack.mcmeta` |
| P-10 `mods.toml` | `META-INF/mods.toml` | 同名（NeoForge 才叫 `neoforge.mods.toml`） | `src/main/resources/META-INF/mods.toml` |
| P-11 物品模型 JSON | 旧格式 | 旧格式（1.21.4 才改 item model definitions） | 无需改动，直接复用 shared |
| P-14 物品 NBT | `getOrCreateTag()` | `DataComponents.CUSTOM_DATA` + `CustomData.update` | `compat/Compat.java` |
| — tick 事件 | `TickEvent.ServerTickEvent` + `phase` | `TickEvent.ServerTickEvent.Post` | `compat/ForgeEvents.java` |
| — 物品标签目录 | `tags/items/` | `tags/item/` | `src/main/resources/data/skylfolk/tags/item/` |

## 需要重点确认的三处（我无法离线验证）

1. **`ForgeSpawnEggItem` 是否仍存在于 Forge 1.21.1。**
   若报"找不到符号"，把 `Compat#createSpawnEgg` 换成注释里给出的
   `Supplier` 版本自定义刷怪蛋即可，shared 代码无需改动。

2. **`TickEvent.ServerTickEvent.Post` 的构造/访问方式。**
   代码里取 `MinecraftServer` 走的是 `ServerLifecycleHooks.getCurrentServer()`，
   刻意避开了 record 访问器（`server()`）与 getter（`getServer()`）的分歧，
   所以这一处应该是安全的。

3. **`RegisterGuiOverlaysEvent` 是否被改名为 `RegisterGuiLayersEvent`。**
   NeoForge 在 1.21 改过名，Forge 侧不确定。若报错，把
   `ClientEvents#onRegisterOverlays` 的参数类型换成 `RegisterGuiLayersEvent`
   并把 `registerAboveAll` 换成 `registerAboveAll` / `registerAbove` 对应方法，
   回调签名相同。

## shared 为什么可以原样复用

`shared/` 里的代码在移植时**一行都不用改**，因为所有会变的 API 都被推到了三处：

- `compat/Compat.java` —— `ResourceLocation`、物品 NBT、刷怪蛋
- `compat/NetworkHandler.java` —— 网络注册与分发（shared 的包类只做
  `FriendlyByteBuf` 编解码）
- `compat/{ForgeEvents,ClientEvents}.java` —— 事件类型

实体、AI、伤害策略、装备规则引擎、指令惩罚、调试棒逻辑全部在 shared，
与 Forge 版本无关。
