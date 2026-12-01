# MCphone: Pocket Dimension

A pocket dimension of your own, opened as the **Personal Dimension** App inside MCphone.

给 MCphone 手机加的一个「个人维度」App：在手机里创建、管理、进出属于自己的维度。地形可选虚空、空岛或超平坦，时间与天气可以锁死，谁能进来由你决定。

## 功能

- **三种地形**：虚空（5×5 石台）、空岛、超平坦
- **空岛尺寸四档**：默认 3×3 / 小 5×5 / 中 10×10 / 大 20×20，点一下切换
- **独立时钟**：每个维度有自己的时间，四种模式——跟随主世界 / 固定白昼 / 固定夜晚 / 自由循环
- **独立天气**：跟随主世界 / 晴 / 雨 / 雷暴
- **访问权限**：私有 / 好友 / 公开，好友分访客、成员、管理员三级，另有封禁名单
- **专属槽位**：每位玩家独占一个维度槽，时间和天气互不干扰
- **完全和平**：自定义 biome，不刷怪
- **返回主世界**：站在任意个人维度里，App 的按钮变成「返回主世界」

App 在手机商店里售价 **1 个铁锭**（改 `DimensionPriceProvider` 可调整或免费）。

## 依赖

| 依赖 | 版本 | 必需 |
|---|---|---|
| Minecraft | 1.20.1 | 是 |
| Forge | 47.4.0+ | 是 |
| MCphone | 1.12.1+ | 是（App 的宿主） |
| Curios | 5.14.0+ | 由 MCphone 带入 |

## 安装

1. 安装 Minecraft Forge 47.4.0 或更高（1.20.1）
2. 把 `mcphone-pocket-dimension-1.0.0.jar` 和 MCphone 一起放进 `mods/`
3. 启动游戏

## 使用

打开手机 → 商店买下「个人维度」→ 打开 App：

- **第一次**：选世界类型、空岛大小、时间、天气、访问权限，点「创建维度」
- **之后**：「世界」页可以改时间 / 天气 / 权限，点「进入」进自己的维度，点「删除」清空重建
- **「权限」页**：好友列表点一行循环切换 访客 → 成员 → 管理员 → 移除；下面可以添加 / 封禁 / 解封 / 访问别人的维度
- 站在任意个人维度里时，按钮变成「返回主世界」

设置改动即时生效，不需要额外确认（删除需要点两次确认）。

## 构建

```powershell
$env:JAVA_HOME = 'path\to\jdk-17'
$env:GRADLE_USER_HOME = 'path\to\.gradle-home'
.\gradle-8.8\bin\gradle.bat build --no-daemon --console=plain
```

产物在 `build\libs\mcphone-pocket-dimension-1.0.0.jar`。

- 需要 JDK 17；ForgeGradle 的 AccessTransformer 步骤在旧版 JDK 17 上会报 `ReadOnlyFileSystemException`
- 编译期需要 MCphone 的 jar 放在 `libs/`（`compileOnly`）
- 国内网络请自行配置 Gradle 镜像或代理

## 已知限制

- 每种地形预注册 8 个维度槽（共 24 个）。同地形第 9 位玩家创建会收到「没有空位」提示，不会与他人共用维度
- 删除维度只清理中心 ±16 区块，建在更远的方块会残留
- 好友列表最多显示 4 行，没有滚动和搜索
- 空岛尺寸只在首次创建时生效
- 仅在 Minecraft 1.20.1 + Forge 47.4.23 上测试

## 许可

All Rights Reserved，详见 [LICENSE.md](LICENSE.md)。

Forge MDK 模板自带的 `README.txt`、`CREDITS.txt`、`changelog.txt`、`LICENSE.txt` 与本模组无关，已从发布用的仓库副本里移除。
