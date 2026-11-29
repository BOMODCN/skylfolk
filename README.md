# 🌸 Skylfolk 「喜欢萝莉」「天穹生灵」

> 🤖 *本文档由 AI 辅助生成，并经作者核对。*

一个 Minecraft Forge 模组 🎮：把僵尸命名为 **喜欢萝莉**，它会变成一只血量 1000、
**刀枪不入** 的飞行 Boss 👻。而唯一能击败它的，是本模组的 **调教棒**（末地烛）🕯️。

| 📋 项目 | 值 |
| --- | --- |
| 模组名 | 天穹生灵 / Skylfolk |
| Mod ID | `skylfolk` |
| 版本 | `1.0.0.0` |
| 产物 | `skylfolk-1.0.0.0.jar` |
| 已构建验证 | **Minecraft 1.20.1 / Forge 47.x** ✅ |
| 源码就绪、未编译 | Minecraft 1.21.1 / Forge 52.x（见 `versions/1.21.1/README.md`） |
| 依赖 | 无 🚫（不需要 GeckoLib / Curios / JEI） |

---

## 🚀 快速开始

```powershell
.\gradlew :versions:1.20.1:build     # 产物：versions/1.20.1/build/libs/skylfolk-1.0.0.0.jar
.\gradlew :versions:1.20.1:runClient # 进游戏调试
.\gradlew :versions:1.20.1:runServer # 起服务器
```

> 💡 本机 PATH 上的 java 是 11，`gradle.properties` 里已写死
> `org.gradle.java.home=C:/java/java17`，换机器时记得改。

## 📛 召唤 Boss

1. 🏷️ **命名牌**：把僵尸命名为「喜欢萝莉」→ 立刻转化为 Boss
2. 🥚 **刷怪蛋**：创造栏「天穹生灵」里的蛋
3. ⌨️ **指令**：`/skylfolk summon`

---

## ⚔️ 战斗规则

### 🛡️ 它无法被攻击

Boss **不会受到任何伤害**，也**无法被任何方式移除**（照搬「氪金萝莉」的防御）：

| 💥 尝试 | 结果 |
| --- | --- |
| 原版武器 / 空手 / 弓箭 / 爆炸 / 岩浆 / 摔落 | ❌ 无效，血量永远是 `1000/1000` |
| 其它模组的武器（无尽剑、砧板、天基屠龙炮…） | ❌ 无效，还会被 Boss **没收** 🎒 |
| `/kill @e[type=skylfolk:loli_boss]` | ❌ 无效 |
| 其它模组的秒杀与清实体工具 | ❌ 无效 |
| **调教棒（本模组）** | ✅ **一击必杀** |

**它照样会攻击你** 🩸 —— 免疫「受到的伤害」和「能否造成伤害」是两件独立的事。
攻击间隔 **5 tick**（原版僵尸 20），普攻 20 点，10% 概率打出 500 点暴击
（有 0.4 秒前摇，眼疾手快就能躲 💨）。还会瞬移贴脸、穿墙、挖穿掩体、隔墙锁定你。

### 🕯️ 唯一击败方式：调教棒

外形是**末地烛**，物品 ID `skylfolk:training_rod`，在创造栏「天穹生灵」里。

> **右键发射 → 命中 Boss → 击败它。** 🎯
> 命中其它任何目标（包括其它生物、方块）**什么都不发生**。

它**只有这一个功能**，而且**不需要任何权限** —— 拿到手就能用。

### 🤫 完全无声 + 嘲讽台词

Boss 不发出任何声音。取而代之的是**嘲讽台词** 💬 ——
12 类共 51 句，随机播放在聊天栏（只发给 32 格内的玩家），
涵盖登场、闲聊、被免疫、受伤、半血、击杀、惩罚、被击败等时机。

### 🩷 末影龙式血条

**Boss 血条悬浮在屏幕正上方**（`ServerBossEvent`），默认粉色、显示 `1000 / 1000`。

---

## 👤 跨存档魅影

只要你在**任意一个存档**里召唤过「喜欢萝莉」，之后进入**其它存档**时 🌌，
出生点附近会站着一个**披着 Boss 皮肤、但没有任何攻击行为**的身影。

| 项 | 说明 |
| --- | --- |
| 它长什么样 | 和 Boss 完全一样（同一张皮肤、同一个模型尺寸） |
| 它会做什么 | **只看着你** 👀。不攻击、不移动、不发出声音 |
| 能打死吗 | 默认不能（和 Boss 一样不可摧毁）。配置 `haunt.removable = true` 可改成普通生物 |
| 状态存哪 | `config/skylfolk-haunt.json` —— 在存档**之外**，所以才能跨存档 |
| 每个存档生成几次 | **一次**。靠 `shadesSpawnedIn` 记录存档名 |
| 关掉它 | `haunt.enabled = false` |

---

## ⌨️ 指令

全部需要权限等级 2。

| 指令 | 说明 |
| --- | --- |
| `/skylfolk summon` | 在脚下召唤一只 Boss 🩷 |
| `/skylfolk state` | 列出所有已加载 Boss 的血量 / 阶段 / 目标 / 速度 |
| `/skylfolk selftest` | **跑 T-01 ~ T-12 自检**，聊天栏直接给 PASS/FAIL 🧪 |
| `/skylfolk gear` | 查看装备规则，并检查自己身上有没有违规装备 |
| `/skylfolk rules` | 查看方块破坏与移动参数 |
| `/skylfolk punish <1-10>` | 权限 4，手动触发指令惩罚 |

### 🐞 `/skylfolk debug ...` — 调试工具

原先「调试棒」的 11 个能力搬到了这里（调教棒因此可以保持"只有一个功能"）：

| 指令 | 说明 |
| --- | --- |
| `debug inspect <目标>` | 实体检查：血量 / 属性 / 全部 Goal / 目标 / 载具 / Boss 阶段 / 授权状态 / 没收件数 |
| `debug target <目标>` | 让该 Mob 立刻锁定你 🎯 |
| `debug ai <目标>` | 开关该 Mob 的 AI |
| `debug damage <目标> <数值>` | 施加指定伤害 —— 验证不死之身 |
| `debug killtest <目标>` | 直接调用 `kill()` —— 验证指令免疫 |
| `debug phase <目标>` | 强制触发一次穿墙瞬移 |
| `debug path <目标>` | 用粒子画出 Boss→目标的射线并高亮挡路方块 |
| `debug nbt <目标>` | 打印实体 NBT |
| `debug block <坐标>` | 方块信息 + 是否在 Boss 可破坏白名单内 + 方块实体 NBT |
| `debug breakblock <坐标>` | 直接破坏方块 |
| `debug taunt <类别>` | 强制最近的 Boss 播一句该类台词（自测用） |

---

## 📊 数值一览

| 项目 | 默认值 | 配置项 |
| --- | --- | --- |
| 血量 ❤️ | 1000 | `boss.maxHealth` |
| **完全免疫一切伤害** | **开**（照搬氪金萝莉） | `boss.invulnerable` |
| 保护期 | `0` = 关闭 | `boss.protectionTicks` |
| 普攻 | 20 | `boss.attackDamage` |
| 暴击 💥 | 10% / 500 点 / 0.4 秒前摇 | `combat.critChance` `critDamage` `critTelegraphTicks` |
| 攻击间隔 | **5 tick** | `boss.attackIntervalTicks` |
| 移动速度 🏃 | 0.145（玩家走 0.1、跑 ≈0.13） | `boss.movementSpeed` |
| 飞行速度 🕊️ | ≈0.31 格/tick（玩家冲刺 ≈0.28） | `boss.flightSpeedFactor` `maxFlightSpeed` |
| 追踪范围 | 128 格；无目标时按 256 格找最近玩家 | `boss.followRange` `hardFollowRange` |
| 穿墙 👻 | 距离 ≤8 格、厚度 ≤3 格、前摇 5 tick、冷却 3 秒 | `movement.phase*` |
| 挖方块 ⛏️ | 每 2 秒检查一次，只挖挡路的那一格 | `movement.break*` |
| 体型 | 0.6 × 1.95，眼高 1.74（与僵尸逐位一致） | — |
| 血条 🩷 | 开 / 粉色 / 显示数值 / 不压暗天空 | `boss.bossBar*` |
| 嘲讽台词 💬 | 开 / 闲聊 15~40 秒 / 冷却 3 秒 / 32 格 | `taunt.*` |
| 跨存档魅影 👤 | 开 / 不可摧毁 / 出生点上方 1 格 | `haunt.*` |
| 调教棒 🕯️ | 速度 1.6、冷却 10 tick、**无需任何权限** | `training_rod.*` |
| 装备没收 🎒 | CONFISCATE / 54 格 / 仅战斗装备 | `gear_guard.*` |

完整配置见 `config/skylfolk-common.toml`，每一项都有中文注释。

> 💡 **想切回"能被打伤"的模式？** 把 `boss.invulnerable` 改成 `false`，
> 原版武器就能造成伤害了（倍率由 `combat.vanillaWeaponMultiplier` 控制，
> 默认 0.047 约等于"10 分钟半血"）。
> 还可以配合 `boss.protectionTicks = 18000` 打开 15 分钟保护期。

---

## ⚠️ 低血量指令惩罚（请务必了解）

**免疫模式下血量恒满，所以狂暴判定改为「每次被攻击都 roll」。** 🎲

Boss 每次被攻击有 **0.2%** 概率触发「指令惩罚」：先给 1.5 秒警告
（聊天 + 动作栏 + 标题 + 灵魂粒子 👻），然后以**权限等级 4** 执行：

- `clear <玩家>` —— 清空背包 🎒
- `kick <玩家> <理由>` —— 强行踢出服务器 🚪

**默认开启。** 不想要就在 `config/skylfolk-common.toml` 里：

```toml
[punish]
  enabled = false           # 一键全关
  kickPlayer = false        # 或只关掉踢人
  punishExempt = ["你的ID"]  # 管理员白名单
```

每次执行都会写 WARN 日志 📝。

---

## 🎒 装备检测与没收

Boss 会定期扫描玩家的装备，命中禁用规则就**没收进自己的储物栏**，
**击杀 Boss 后统一掉落**（所以误判可以挽回 ✅）。

- 扫描范围默认只看**被 Boss 锁定的玩家**
- 只有「确实是战斗装备」才会触发非原版规则
  （主手/副手必须有攻击力加成、护甲槽必须有护甲值）——
  这样 Create 扳手、背包、食物、工具不会被误判 🔧
- 储物栏默认 54 格，装不下的部分掉在玩家脚下，绝不凭空吞掉
- 剥离时把物品完整 SNBT 写进 WARN 日志，误判可照着还原

### 🚫 「氪金萝莉」（LoliPickaxe）已被完全封禁

调研了它的源码之后，`banned_gear.json` 内置了针对它的规则：

- **命名空间规则 `lolipickaxe`** —— 一条覆盖它全部 28 个物品 + 5 个方块
- 精确列表：`loli_pickaxe`（左键秒杀 + 右键 50 格范围秒杀）、
  `small_loli_pickaxe`（范围攻击，伤害可达 1.8×10¹⁹）、
  `loli_dispersal`、`bug_entity_clear`、`loli_spawn_egg`
- **索敌排除**：Boss 不会把它的萝莉实体当目标
  （那只萝莉因自身白名单机制几乎完全免伤，Boss 打它纯属白费力气；
  而且它的击杀经验是 `Integer.MAX_VALUE`）
- Boss 的 `setHealth` / `die` / `discard` 三层接管，正是为了挡住它的
  `setHealth(0)` → `die()` → `discard()` 击杀链

---

## 🔥 规则可以热改（数据包）

```
data/<你的命名空间>/skylfolk/banned_gear.json       # 装备禁用规则
data/<你的命名空间>/skylfolk/breakable_blocks.json  # 可破坏方块策略
data/<你的命名空间>/skylfolk/legit_damage.json      # 「圆满伤害」白名单（invulnerable=false 时才生效）
```

模组内置的那一份会被**后加载的命名空间覆盖**（内置 `skylfolk:` 先处理），
改完 `/reload` 生效，不用重启 ♻️。

---

## 🧩 大型整合包部署建议

| 配置 | 默认 | 说明 |
| --- | --- | --- |
| `boss.invulnerable` | `true` | 免疫一切。这就是需求本身 |
| `boss.excludeLoliPickaxeTargets` | `true` | 别关，理由见上 |
| `gear_guard.nonVanillaWeaponsOnly` | `true` | **保持开启**，否则任何非原版手持物都会被没收 |
| `gear_guard.action` | `CONFISCATE` | **别改成 `DESTROY`**，没收是可逆的 |
| `gear_guard.warnBeforeStrip` | `0` | 设为 1~2 时先警告几次再没收 |
| `gear_guard.scanTargets` | `TARGET_ONLY` | 只有被 Boss 锁定的玩家才被扫 |
| `general.scanIntervalTicks` | `20` | 命名牌兜底扫描间隔；玩家多可调大 |

性能：装备扫描 10 tick 一次且只扫目标；攻击者判定只看主手/副手并带 20 tick 缓存；
缓存表每 5 分钟清理；**网络层已整个移除**。

---

## 🏗️ 架构

```
shared/            双版本共用（≈95% 代码：实体、AI、战斗、装备规则、指令）
versions/1.20.1/   薄版本层：Compat / ForgeEvents / ClientEvents / SkyfolkReloadListener
versions/1.21.1/   同构，见该目录 README
```

会随 MC 版本变化的 API 全部收口在两处：`Compat`（ResourceLocation / 物品 NBT / 刷怪蛋）
与事件类。**伤害判定刻意覆写 `LivingEntity#hurt` 而不是订阅事件**，
直接绕开了 1.20.1 `LivingHurtEvent` → 1.21.1 `LivingIncomingDamageEvent` 的改名；
不死之身同理，走方法覆写而非事件，因此不受版本差异影响。

`shared/.../entity/LoliBossEntity.java` 的类注释里记录了「为什么必须覆写 `setHealth`」
的完整推理 —— 改动前请先读它 📖。

---

## 📜 许可证

本项目基于 **MIT License** 开源，© 2026 BOMOD。

这是一份极为宽松的许可证：✅ 可商业使用　✅ 可修改　✅ 可再分发　✅ 可私有化使用，
无需开源衍生作品。唯一的条件是保留版权与许可声明。完整条款见 [LICENSE](LICENSE)。

---

## 作者与项目地址

| 项目 | 说明 |
| --- | --- |
| 原作者账号 | **ZHCOOL520**（BOMOD 使用过的旧 GitHub 用户名，现已不指向本项目） |
| 原项目地址 | <https://github.com/ZHCOOL520/skylfolk>（旧用户名已失效，链接可能打不开） |
| 现作者 | **BOMOD** — <https://github.com/BOMODCN> |
| 现项目地址 | <https://github.com/BOMODCN/skylfolk> |
