# 开源底盘重选（对齐新设计）

新设计关键词：**四队固定岛、按日刷块表、每岛计次抬高、D2 原版下界+下界 PvP、D5 屏障撤+类床信标、自然回血开、终局缩圈**。

经典 Wonderland UHC + 随机浮空岛世界生成本套 **不再是最优主底盘**（仍可作分队参考，但玩法内核变了）。

---

## 总览：推荐 fork 矩阵

| 你们需要的能力 | 推荐开源底盘 | 许可 | 适合度 | 建议改法 |
|----------------|--------------|------|--------|----------|
| **按阶段加权刷块/刷怪/刷箱** | [BentoBox AOneBlock](https://github.com/BentoBoxWorld/AOneBlock) | EPL-2.0 | ★★★★★ | 把「挖魔方」改成「定时/区域随机刷」；`phases/*.yml` 权重表直接对应 D1～D5；加每岛 `spawnCount`≥100 后 Y+40 |
| 队岛 / 虚空世界 / 保护 | [BentoBox](https://github.com/BentoBoxWorld/BentoBox) + BSkyBlock 或自粘贴 4 岛 | EPL-2.0 | ★★★★☆ | 固定 4 岛、关随意建岛；或只用 BentoBox API 管队伍领地 |
| 岛边界 / 屏障感 | [BentoBox Border](https://github.com/BentoBoxWorld/Border) | EPL-2.0 | ★★★★☆ | D1～D4 用 barrier/vanilla 边界锁岛；D5 关掉 =「屏障消失」 |
| 虚空世界生成 | [VoidWorldGenerator](https://github.com/HydrolienF/VoidWorldGenerator) | 见仓库 | ★★★★★ | 主世界虚空 + 粘贴 4 座队岛 schematic |
| 粘贴岛 / 信标结构 | [WorldEdit](https://github.com/EngineHub/WorldEdit) / FAWE | GPL-3.0 | ★★★★★ | 工具向，不改玩法逻辑 |
| **类床：毁后极限** | [Screaming BedWars](https://github.com/ScreamingSandals/BedWars)（LGPL-3.0）或 [BedWars1058](https://github.com/andrei1058/BedWars1058)（GPL-3.0） | 见左 | ★★★☆☆ | **不要整服当起床战争开**；抽「床毁→队进极限/不可复活」事件逻辑；信标自下而上拆层需自研 |
| 极限 / 死亡旁观 | 自研最省事；参考 [Tiny-Lives](https://github.com/TinyTank800/Tiny-Lives) 思路 | 各异 | ★★★☆☆ | 信标灭 → 该队 `hardcore`/旁观；四床全灭 → 全员极限 |
| 终局缩圈 | 自研 `SkyCivSchedule`（已有）或原版 `WorldBorder` | MIT | ★★★★★ | `day5_endgame` 已设计 |
| 每世界 PvP | 自研（主世界/下界分开） | — | ★★★★★ | D2 起仅 `world_nether` 开 PvP；D5 主世界也开 |
| 定时随机掉落参考 | [GameduJS/Randomizer](https://github.com/GameduJS/Randomizer) | 见仓库 | ★★☆☆☆ | 小、偏短局；可抄「定时往平台丢随机物」循环，表用 AOneBlock 更强 |
| 加权刷石机参考 | [uxmSkyblock](https://github.com/UXPLIMA/uxmSkyblock) generators | 见仓库 | ★★☆☆☆ | 生存空岛向，Chunklock 依赖其生态；作生成器权重参考即可 |
| 旧：Wonderland UHC | [Update-WonderlandUHC](https://github.com/C6Yelan/Update-WonderlandUHC) | GPL-3.0 | ★★☆☆☆ | **降级**：仅可借分队 GUI；自动缩圈/禁回血与新设计冲突 |
| 旧：Revamped Floating Islands | [klinbee/…](https://github.com/klinbee/Revamped-Floating-Islands) | MIT | ★☆☆☆☆ | **降级**：你们要固定 4 队岛 + 原版下界，不是全图浮空岛生成 |

---

## 按玩法模块怎么选

### 1. 刷块引擎（最高优先 fork）

**首选：[AOneBlock](https://github.com/BentoBoxWorld/AOneBlock)**

- 已有 **phase YAML 加权池**：方块 / 怪 / 箱同源权重，和你们 D1 basic → D2 deep → D4 prep 完全同构  
- 按 **岛** 记进度（挖块次数）→ 很容易改成「每岛 spawnCount，满 100 后 elevate Y+40」  
- 事件：`MagicBlockEvent` 等，可挂日程切换 phase  

**改造方向（不要当原版 OneBlock 玩）：**

- 魔方可改为「岛中心喷口 / 定时多点随机落点」  
- `phases` 映射：`0_basic` `1_deep` `2_elevated` `3_prep` `4_war`  
- D3 起读 `elevate-per-island`  

**备选：** Randomizer（定时掉落简单）、自研 `SkyCivSpawner`（若不想吃 BentoBox 依赖）。

### 2. 四队岛 + 屏障

**推荐组合：**

```text
VoidWorldGenerator（虚空主世界）
+ WorldEdit 粘贴 4 岛 schematic
+ BentoBox 岛保护 / 或 WorldGuard 四区域
+ BentoBox Border（D1–D4 锁岛，D5 关）
```

下界：**不要**用浮空岛数据包；用 Multiverse/Paper 默认 `world_nether`（原版）。

岛间「屏障」两种实现：

| 方案 | 做法 |
|------|------|
| A. Border 插件 | 每岛一圈 barrier/vanilla border，D5 卸载 |
| B. 自研 | 四岛之间 barrier 墙 / 禁止穿越，D5 `/fill` 拆掉 |

A 改现成插件更快；B 更贴「岛与岛之间一堵墙」。

### 3. 信标 = 床（核心自研 + 起床战争参考）

**没有**现成「下界合金金字塔 + 必须自下而上拆」的开源插件。

| 来源 | 能抄什么 | 别整包用的原因 |
|------|----------|----------------|
| Screaming BedWars | 床毁事件、队灭、不可复活、多队 | 短局竞技场，和 5 日文明冲突 |
| BedWars1058 | 成熟床逻辑、队系统 | GPL、体量大、绑定小游戏流程 |

**建议：** 自研 `SkyCivBeacon`，只参考 BedWars 的「床状态机」；拆除规则（底层→熄灭→拆信标、己方可修）自己写。

### 4. 日程 / PvP / 缩圈

继续以自研 **`SkyCivSchedule`** 为主（已有），扩展：

- `nether` / `nether-pvp` / `barriers` / `spawn-team-beacons`  
- 监听「四信标全灭」→ `day5_endgame`  

Wonderland **不必再作为规则核心**。

### 5. 数据包还要不要？

| 数据包 | 新设计下的角色 |
|--------|----------------|
| Revamped Floating Islands | 可选灵感；**不建议**当地形主方案 |
| 自研结构数据包 / schematic | 队岛、信标金字塔预设 |
| 原版下界 | 直接用，无需岛化数据包 |

---

## 建议的新技术栈（目标态）

```text
Paper 1.21.x + Java 21
├── VoidWorldGenerator          # 虚空主世界
├── WorldEdit / FAWE            # 粘贴 4 岛 + 信标
├── BentoBox (+ Border)         # 可选：岛保护与 D1–D4 边界
├── AOneBlock（fork 改刷块）    # 或完全自研 SkyCivSpawner
├── SkyCivSchedule（自研）      # 五日切规则 / 终局缩圈
├── SkyCivBeacon（自研）        # 类床信标 + 极限
└── LuckPerms + Chunky
```

若想依赖更少：**虚空 + WE + 自研 Spawner/Beacon/Schedule**，不引入 BentoBox；刷块权重表可从 AOneBlock 的 YAML **抄格式、不抄运行时**。

---

## 还要不要留仓库里的旧底盘？

| 路径 | 建议 |
|------|------|
| `plugins/wonderland-uhc/` | 降级为参考或移除；别当主玩法 |
| `datapacks/floating-islands*` | 降级；改用固定 schematic 岛 |
| `plugins/skyciv-schedule/` | **保留并扩展** |

---

## 实现优先级（基于新选型）

1. 定 4 岛 schematic + 虚空世界（VoidWorldGenerator + WE）  
2. Fork/抄 AOneBlock 权重表 → `SkyCivSpawner`（每岛计次 + D3 抬高）  
3. 屏障开关（Border 或自研）接 `phases.yml`  
4. `SkyCivBeacon` 信标战  
5. 接 `day5_endgame` 缩圈  

---

## 许可速记

- BentoBox 系：EPL-2.0（衍生注意 EPL）  
- Screaming BedWars：LGPL-3.0（链库较友好）  
- BedWars1058 / Wonderland：GPL-3.0（改则开源分发）  
- WorldEdit：GPL-3.0  
- SkyCiv 自研：建议 MIT  
