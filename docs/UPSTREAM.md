# Upstream bases

完整选型见 [`STACK.md`](STACK.md)。代理：本机 `ALL_PROXY=socks5://127.0.0.1:7890`（FlClash）。

## 新底盘（已 clone，保留各自 `.git` 便于 pull）

| Path | Upstream | HEAD (拉时) | License | 用途 |
|------|----------|-------------|---------|------|
| `plugins/aoneblock/` | https://github.com/BentoBoxWorld/AOneBlock | ed3d9dc | EPL-2.0 | 刷块阶段权重表 / fork 主候选 |
| `plugins/bentobox/` | https://github.com/BentoBoxWorld/BentoBox | bf0f80d | EPL-2.0 | 岛平台（AOneBlock/Border 依赖） |
| `plugins/bentobox-border/` | https://github.com/BentoBoxWorld/Border | 59d5336 | EPL-2.0 | D1–D4 岛边界，D5 关 |
| `plugins/void-world-generator/` | https://github.com/HydrolienF/VoidWorldGenerator | 601bcc2 | 见仓库 | 虚空主世界 |
| `refs/screaming-bedwars/` | https://github.com/ScreamingSandals/BedWars | af45d54 | LGPL-3.0 | **仅参考**类床事件，勿整包当主玩法 |
| `plugins/skyciv-schedule/` | 自研 | — | MIT | 五日日程 |

## 旧底盘（已标 DEPRECATED）

| Path | Upstream | 状态 |
|------|----------|------|
| `plugins/wonderland-uhc/` | Update-WonderlandUHC | 降级，见目录内 `DEPRECATED.md` |
| `datapacks/floating-islands-src/` | Revamped Floating Islands | 降级，见 `DEPRECATED.md` |

## 更新上游

```bash
export ALL_PROXY=socks5://127.0.0.1:7890
./scripts/pull-upstream.sh
# 或单个：
git -C plugins/aoneblock pull --ff-only
```
