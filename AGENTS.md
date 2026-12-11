# AGENTS.md

《失血》（Lose Blood）—— 独立的 Fabric 模组工程，起点 1.21.1。不是《遗尘往事》的模组。

## 这是什么

- 路径：`D:\Codes\Minecraft\LoseBlood`
- mod_id `lose_blood`，包 `com.fantasyclouds.lose_blood`，MIT
- 多版本工程：`versions/<版本名>/` 一个目录一个可独立发布的 jar，共享根 `src/`
- 前置：LDLib2 + Cloudslib + Patchouli + Fabric Language Kotlin + Fabric API

## 常用命令

```powershell
# 用包装器（它负责网络修正，见 docs/ARCHITECTURE.md 的"已知坑"）
powershell -File tools/gw.ps1 buildAll
powershell -File tools/gw.ps1 :1.21.1-fabric:build
powershell -File tools/gw.ps1 printMatrix
powershell -File tools/gw.ps1 :1.21.1-fabric:runServer
```

产物：`versions/<版本名>/build/libs/lose_blood-<mod_version>+<mc_version>.jar`

## 红线

- **不要升 Loom**：LDLib2 的 jar 是用 Loom 1.19.2 打的，升上去要 JVM 25 + Gradle 9.8；
  现有做法是 `tools/prepare-ldlib2.ps1` 抹掉 jar 里的版本标记，Loom 停在 1.11.8
- **不要升 fabric-language-kotlin 到 1.14**：会把 loader 拖到 0.19.5，和 Loom 给 1.21.1
  配的 Mixin 0.8.7 冲突（启动炸 `IAdviceProvider`）。loader 已在
  `version-module.gradle` 里钉死，别删那段 `resolutionStrategy.force`
- **不要换成 `2.2.46.a` 这类 alpha 版**：loader 解析不了它的版本号，`depends.ldlib2` 必然失败
- 依赖版本写死，不用 `latest.release` / `-SNAPSHOT`
- 客户端代码不进 `LoseBlood`；入口分开（`LoseBlood` / `LoseBloodClient`）
- 改共享 `src/` 之后必须跑 `buildAll`，确认所有版本都还能编
- `tools/*.ps1` 必须存成 **UTF-8 with BOM**，否则 PowerShell 5.1 解析就报语法错
- **前置的 JiJ 必须手动补进 dev 类路径**（`libs/jij/`）：正式环境 loader 会展开，dev 不会。
  目前两个：LDLib2 的 taffy/yoga、Patchouli 的 fiber。缺了在入口炸 `NoClassDefFoundError`。
- CloudsLib 改动在 `..\cloudslib-fabric`，改完要 `publishToMavenLocal` 这边才拿到新版本。
- 不在仓库里 `git commit` / `push`，除非用户明确要求
- 不提交 `run/`、`build/`、`.gradle/`、`gradle/hosts-zh.txt`（本机网络快照）

## 详细

架构、加版本的步骤、前置的三个约束、网络坑：`docs/ARCHITECTURE.md`
前置 jar 的来源与更新方式：`libs/README.md`
