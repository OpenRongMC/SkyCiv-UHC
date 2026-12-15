# SkyCiv UHC

空岛文明 / 长线活动（4 队 × 3～5 人，5 天标准版）。

基于开源底盘 + 自研日程；玩法为 **按日刷块升级 + 下界 PvP + D5 信标战**（自然回血开启）。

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
| ~~规则~~ | `plugins/wonderland-uhc/` | **已降级** |
| ~~浮空岛包~~ | `datapacks/floating-islands*` | **已降级** |

选型说明：[`docs/STACK.md`](docs/STACK.md)。用代理更新上游：`./scripts/pull-upstream.sh`。

设计说明见 [`docs/DESIGN.md`](docs/DESIGN.md)，教程 [`docs/TUTORIAL.md`](docs/TUTORIAL.md)，直播 [`docs/STREAM.md`](docs/STREAM.md)，日程见 [`docs/PHASES.md`](docs/PHASES.md)。

## 运行要求

- Paper **1.21.11**
- Java **21+**
- 依赖插件：LuckPerms、Chunky（Wonderland 必需）

## 快速构建日程插件

```bash
cd plugins/skyciv-schedule
JAVA_HOME=/usr/lib/jvm/java-26-openjdk   # 或任意带 javac 的 JDK 21+
gradle jar
# 产物: build/libs/SkyCivSchedule-0.1.0.jar
```

或：`./scripts/build-skyciv.sh`

## 服务端摆放（示意）

```text
server/
  paper.jar
  plugins/
    LuckPerms.jar
    Chunky.jar
    WonderlandUHC.jar          # 从 wonderland-uhc Releases 或自行 gradle shadowJar
    SkyCivSchedule-0.1.0.jar
  world/datapacks/
    Revamped_Floating_Islands/ # 建世界时启用，或拷自 datapacks/floating-islands
```

建世界时启用浮空岛数据包；开赛前 Chunky 预生成到半径 2200。

## 开赛

1. Wonderland：分好 4 队、关自动缩圈（或调到极大），散点开局  
2. `/skyciv start` — 按 `phases.yml` 推 5 天阶段  
3. `/skyciv status` 查看进度；必要时 `/skyciv force <id>`

## 许可摘要

- Wonderland 改动分发 → GPL-3.0  
- 浮空岛数据包 → MIT  
- SkyCivSchedule → MIT（见 `plugins/skyciv-schedule/LICENSE`）
