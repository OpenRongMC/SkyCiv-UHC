# 5 天标准版日程（PHASES）

与 `plugins/skyciv-schedule/src/main/resources/phases.yml` 对齐。  
自然回血全程 **开**。难度：**D1 普通**，**D2 起困难**。主世界 PvP 自 D4；下界 PvP 自 D2。

开局：D1 当天约定时间执行 `/skyciv start`。

| 日 | 阶段 id | 建议钟点 | 难度 | 主世界 PvP | 下界 | 屏障 | 要点 |
|----|---------|----------|------|------------|------|------|------|
| D1 | `day1_basic` | 20:00 | 普通 | 关 | 关 | 有 | 基础魔法块物资；`TREE` 含全树种 |
| D2 | `day2_deep` | 12:00 | 困难 | 关 | **开** | 有 | 深层矿/岩浆（冰/岩浆块流体标签） |
| D3 | `day3_climb` | 12:00 | 困难 | 关 | 开 | 有 | 挖满 100→抬高 Y+40；再挖 100→**传送门+图书馆** |
| D4 | `day4_war` | 12:00 | 困难 | **开** | 开 | **无** | 四队满级下界合金信标战 |
| D5 | `day5_endgame` | **事件** | 困难 | 开 | 开 | 无 | 四信标全灭 → 全员极限 + **缩圈** |

`day5_endgame` 由 `SkyCivBeacon` 在四座信标全灭时触发。

## 管理员指令

```text
/skyciv status|start|next|force|setday <1-5> [reset]|reload
/skyspawn status|force|pad|reset|…
/skybeacon status|spawn|team <player> <color>|reload
```
