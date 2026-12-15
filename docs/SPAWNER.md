# SkyCivSpawner

AOneBlock：每队一个魔法块，挖 → 同格再生。

## 特殊

| 项 | 行为 |
|----|------|
| `TREE` | 随机品种 **整棵树**（`World.generateTree`：橡/云杉/白桦/丛林/金合欢/深色/红树/樱花/苍白/杜鹃/绯红/诡异） |
| `WATER` | 放置为带标签的 **冰**；挖掉掉落带 PDC/CMD 的冰；再放置 → 水 |
| `LAVA` | 放置为带标签的 **岩浆块**；同理放置 → 岩浆 |
| D3 | 挖满 `elevate-after` → 抬高；再挖 `portal-after-elevated` → **原版**要塞传送门房间 + 图书馆（`StrongholdPieces`） |

## 指令

```text
/skyspawn status|on|off|tier|elevate|force|pad|reset|reload
```
