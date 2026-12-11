[English](README.en_us.md) | 中文

# Lose Blood · 失血

一个独立的 Minecraft 模组，围绕"失血"这一机制展开。不依赖、也不属于任何整合包。

当前是角色与疾病框架的测试版，包含血容量属性、人形血量 HUD、一种手动触发的测试疾病，以及角色配置编辑器。

## 环境

| 项目 | 值 |
|---|---|
| 平台 | Fabric |
| Minecraft | 1.21.1 |
| Java | 21 |
| 前置 | Fabric Loader（≥ 0.16）、Fabric API、**LDLib2**、**CloudsLib**、**帕秋莉手册**、Fabric Language Kotlin |

LDLib2 是 UI / 渲染 / 数据同步库，本模组的界面和特效都建在它上面，
所以它属于硬前置，版本不低于 2.2.42。CloudsLib 提供物品名对照、注册表快照和 HUD 布局；
帕秋莉手册用于游戏内手册书。三者都要客户端和服务端两侧都装。

后续会按版本模块补齐其它 Minecraft 版本，同一份代码、各出各的 jar。

## 构建

```powershell
powershell -File tools/gw.ps1 buildAll     # 构建所有版本
powershell -File tools/gw.ps1 printMatrix  # 看当前支持的版本矩阵
```

产物在 `versions/<版本名>/build/libs/` 下，直接丢进 `mods/` 即可。

（`tools/gw.ps1` 只是 `gradlew` 的包装器，额外处理本机访问 Fabric 仓库时的
网络限速问题；环境正常的机器上直接 `./gradlew buildAll` 一样。）

## 使用

在开启作弊的测试世界输入 `/loseblood editor`，可编辑角色的血容量、疾病参数和表现文案。用 `/loseblood status` 查看当前角色和状态。详细操作见[测试流程](docs/ROLE-PLAYTEST.md)。

## 许可

MIT。
