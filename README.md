# SkyCiv UHC

空岛文明 / 长线活动（4 队 × 3～5 人，5 天标准版）。

基于开源底盘 + 自研插件套件；玩法为 **按日刷块升级 + 下界 PvP + D4 信标战 + D5 终局缩圈**（自然回血开启）。

| 组件 | 路径 | 来源 |
|------|------|------|
| 刷块底盘 | `plugins/aoneblock/` | [AOneBlock](https://github.com/BentoBoxWorld/AOneBlock) |
| 岛平台 | `plugins/bentobox/` | [BentoBox](https://github.com/BentoBoxWorld/BentoBox) |
| 岛边界 | `plugins/bentobox-border/` | [Border](https://github.com/BentoBoxWorld/Border) |
| 虚空世界 | `plugins/void-world-generator/` | [VoidWorldGenerator](https://github.com/HydrolienF/VoidWorldGenerator) |
| 类床参考 | `refs/screaming-bedwars/` | [Screaming BedWars](https://github.com/ScreamingSandals/BedWars) |
| 日程 | `plugins/skyciv-schedule/` | 自研 `SkyCivSchedule` |
| 刷块 | `plugins/skyciv-spawner/` | 自研 `SkyCivSpawner`（参考 AOneBlock 权重表） |
| 信标 | `plugins/skyciv-beacon/` | 自研 `SkyCivBeacon` |
| 直播看板 | `plugins/skyciv-stream/` | 自研 `SkyCivStream`（旁观号，不进队） |
| 直播锁视角 | `client-mods/skyciv-stream-lock/` | 自研 Fabric 客户端模组 `SkyCivStreamLock` |
| ~~规则~~ | `plugins/wonderland-uhc/` | **已降级** |
| ~~浮空岛包~~ | `datapacks/floating-islands*` | **已降级** |

选型说明：[`docs/STACK.md`](docs/STACK.md)。用代理更新上游：`./scripts/pull-upstream.sh`。

设计说明见 [`docs/DESIGN.md`](docs/DESIGN.md)，教程 [`docs/TUTORIAL.md`](docs/TUTORIAL.md)，刷块 [`docs/SPAWNER.md`](docs/SPAWNER.md)，直播 [`docs/STREAM.md`](docs/STREAM.md)，日程见 [`docs/PHASES.md`](docs/PHASES.md)。

## 运行要求

- Paper **1.21.11**
- Java **21+**
- 可选插件：LuckPerms（权限管理）、Chunky（预生成区块）

## 快速构建自研插件

一次性构建四套 `skyciv-*` 插件：

```bash
./scripts/build-skyciv.sh
```

或单独构建某个插件（以 `skyciv-schedule` 为例）：

```bash
cd plugins/skyciv-schedule
JAVA_HOME=/usr/lib/jvm/java-26-openjdk   # 或任意带 javac 的 JDK 21+
gradle jar
# 产物: build/libs/SkyCivSchedule-0.1.0.jar
```

## 服务端摆放（示意）

```text
server/
  paper.jar
  bukkit.yml                   # 需将 world 的 generator 指向 SkyCivSchedule（虚空主世界）
  plugins/
    SkyCivSchedule-0.1.0.jar   # 日程、虚空世界、十字屏障、教程与选队
    SkyCivSpawner-0.1.0.jar    # 岛心魔法块、整树/流体标签、试炼密室与要塞
    SkyCivBeacon-0.1.0.jar     # 四队满级下界合金信标与淘汰机制
    SkyCivStream-0.1.0.jar     # 直播旁观号看板与视角绑定（可选）
    LuckPerms.jar              # 可选
```

如需直播旁观号硬锁视角，可在旁观客户端安装 `client-mods/skyciv-stream-lock/` 构建出的 `SkyCivStreamLock`（Fabric 1.21.11）。

## 开赛

1. 玩家进服后阅读自动弹出的原版说明书并点击确认，随后在选队 GUI 加入红/蓝/绿/黄四队（管理员可用 `/skyteam set` 调整）
2. `/skyciv start` — 按 `phases.yml` 推 5 天阶段（D5 终局缩圈由 `SkyCivBeacon` 在四座信标全灭时自动触发）
3. `/skyciv status` 查看进度；必要时 `/skyciv force <id>` 或 `/skyciv setday <1-5>`

## 许可摘要

- 自研模块（`skyciv-*` 与 `skyciv-stream-lock`）→ MIT（见根目录 `LICENSE`）
- 上游参考/子模块（BentoBox 系 EPL-2.0、Screaming BedWars LGPL-3.0、Wonderland GPL-3.0）→ 见各自仓库与 [`docs/STACK.md`](docs/STACK.md)
