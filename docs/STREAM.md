# SkyCivStream — 直播旁观号

小号（`cam`）OBS 采集：右侧四队看板 + **原生旁观绑定视角**（`setSpectatorTarget`）。

## 服务端（已装）

- 插件：`SkyCivStream`
- 配置：`plugins/SkyCivStream/config.yml`
- 不加入红蓝绿黄队
- 只在未绑定时才重新 `setSpectatorTarget`（避免刷包拆相机）
- 拦截 Shift / 非 SPECTATE 传送，防止解开绑定

```yaml
auto-observers:
  - cam
auto-cycle-players: true
cycle-seconds: 12
# 留空则不在右侧看板显示
sidebar-qq: "YOUR_QQ_GROUP"
sidebar-address: "play.example.com:25565"
```

| 指令 | 说明 |
|------|------|
| `/skystream on` | 开启旁观并绑定 |
| `/skystream off` | 关闭 |
| `/skystream cycle on\|off` | 轮播开关 |
| `/skystream follow <玩家>` | 指定绑定目标 |
| `/skystream status` | 状态 |

## 客户端模组（强烈建议）

原生旁观的「Shift 退出」主要在客户端处理，服务端拦不住时会松绑。装这个模组后视角硬锁：

- 模组 jar：`client-mods/dist/SkyCivStreamLock-0.1.0.jar`
- 版本：Fabric **1.21.11** + Fabric API
- 放入直播号客户端的 `mods/` 目录，与越肩第三人称模组一起用

作用：

1. 接收服务端锁定目标 UUID（通道 `skycivstream:lock`）
2. 每 tick 把相机实体设回该玩家（原生旁观相机）
3. Mixin 拦截 `setCameraEntity(自己)`，Shift 无法解开
