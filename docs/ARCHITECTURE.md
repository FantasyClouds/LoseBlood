# 架构：一个版本一个模块，一份源码

面向要改这个工程的人（包括以后的我自己）。玩家文档看 `README.md`。

## 目录

```
gradle.properties               全局身份（mod_id / group / 版本）+ loom_version + default_version
settings.gradle                 自动发现 versions/*/ 里的版本模块；插件仓库与 Loom 版本
build.gradle                    根项目不做构建，只提供 buildAll / cleanAll / printMatrix / runClient 别名
gradle/version-module.gradle    所有版本共用的构建逻辑（身份、Java、共享源码挂载、占位符展开、loader 钉死）
gradle/hosts-zh.txt             本机网络快照（工具生成，不进仓库）

src/main/java                   共享 Java 源码
src/main/resources              共享资源：fabric.mod.json、mixins 配置、lang、贴图

libs/                           进仓库的离线前置 jar（LDLib2 + 它 JiJ 的 taffy/yoga）
tools/gw.ps1                    带网络自愈的构建入口
tools/prepare-ldlib2.ps1        前置 jar 的预处理（抹掉 Loom 版本标记）
tools/pick-fabric-ip.ps1        重测并刷新 hosts 快照

versions/1.21.1-fabric/        一个版本 = 一个可独立发布的 jar
  gradle.properties            该版本的依赖矩阵：MC / Yarn / Loader / API / Kotlin / LDLib2 / Java
  build.gradle                 该版本的 loader 依赖
  run/                         该版本的运行目录（不进仓库）

docs/ARCHITECTURE.md           本文
```

## 为什么这么切

**共享的是源码目录，不是 jar。** 根 `src/` 被每个版本模块挂成自己的 `srcDir`，
所以不存在"库模块没被打进 jar"这类问题，dev 环境和线上 jar 的类路径一致。
代价是：共享源码必须能在所有目标版本上编译通过。

**版本模块只放 loader 相关的东西。** `minecraft` / `mappings` / `modImplementation`
这些依赖天生跟 MC 版本和 loader 绑定，写在各模块里；`version-module.gradle`
只放跟它们无关的部分，将来加 NeoForge 模块也能直接复用。

**占位符而不是多份 json。** `fabric.mod.json` 与 `*.mixins.json` 里写
`${version}` `${minecraft_version}` `${java_version}` `${mixin_compat_level}`，
构建时按当前模块的矩阵展开。所以一份 `fabric.mod.json` 能同时服务 1.21.1（Java 21）
和将来的 1.20.1（Java 17）。

## 加一个版本

以加 1.20.1 为例，四步：

1. 复制目录：`versions/1.20.1-fabric` ← 复制 `versions/1.21.1-fabric`
   （不要复制 `run/` 和 `build/`）。
2. 改 `versions/1.20.1-fabric/gradle.properties` 的矩阵行：`minecraft_version`、
   `yarn_mappings`、`loader_version`、`fabric_api_version`、`java_version=17`，
   以及前置的 `ldlib2_version` / `ldlib2_jar` / `kotlin_version`。
3. 跑 `powershell -File tools/gw.ps1 :1.20.1-fabric:build`。编译器会说哪几处 API 不兼容。
4. 按不兼容的地方决定拆法：
   - 只是**一两个工具方法**不同 → 在共享代码里用接口/工厂隔开（推荐，行数最少）。
   - 是**整块实现**的写法不同 → 把这块从 `src/main/java` 移进
     `versions/<版本>/src/main/java`，只在该版本存在；共享部分留接口。

`settings.gradle` 会自动 include 新目录，不用手改；`printMatrix` 能确认它进来了。

> 别按版本号猜 API 断点。每次都要用实际 jar 或编译错误确认，不是"看起来差不多"。

## 前置

LoseBlood 有四个前置，全部在 `versions/1.21.1-fabric/gradle.properties` 里定版本：

| 前置 | modid | 来源 | 说明 |
|---|---|---|---|
| Fabric API | `fabric-api` | maven.fabricmc.net | 基础 |
| LDLib2 | `ldlib2` | Modrinth（离线 jar 在 `libs/`） | UI / 渲染 / 数据同步 |
| CloudsLib | `cloudslib` | **本机 mavenLocal**（`cloudslib-fabric` 工程发布） | 物品名对照、注册表快照、HUD 布局、存储 |
| 帕秋莉手册 | `patchouli` | BlameJared maven | 手册书 |

CloudsLib 的坐标是 `com.fantasyclouds:cloudslib:1.1.0+1.21.1`，改完 `cloudslib-fabric` 要在那边
`publishToMavenLocal`，这边才拿得到新版本（`build.gradle` 里加了 `mavenLocal()`）。

Patchouli 的坐标是 `vazkii.patchouli:Patchouli:1.21.1-93-FABRIC`，仓库
`https://maven.blamejared.com`。它的 pom 会拖 `me.zeroeightsix:fiber`（runtime），而 fiber 其实
已经被 Patchouli 自己 JiJ 了，所以依赖上写了 `transitive = false`。

### JiJ 在 dev 环境不会展开（踩过两次）

正式环境 fabric-loader 会把 jar 内 `META-INF/jars/` 展开，**dev 运行不会**。目前有两个前置
带 JiJ，缺了都会在入口处炸 `NoClassDefFoundError`：

| 前置 | JiJ 内容 | 缺了报什么 |
|---|---|---|
| LDLib2 | `taffy-1.1.5`、`yoga-1.0.0` | `dev/vfyjxf/taffy/style/TaffyDisplay` |
| Patchouli | `fiber-0.23.0-2` | `io/github/fablabsmc/.../ConfigType` |

两个前置的 JiJ 我都从原件里抽出来放了 `libs/jij/`，用 `runtimeOnly files(...)` 加进 dev 类路径
（只在 dev 生效，不会打进我们的 jar）。

## 前置：LDLib2

Fabric 版**只发在 Modrinth**（slug `ldlib2-fabric`，mod id 仍是 `ldlib2`）。
官方文档里的 `com.lowdragmc.ldlib2:ldlib2-neoforge-*` 是 NeoForge 坐标，
FirstDark 的 snapshots 仓库里没有 fabric 版。

本工程用 `libs/` 里的离线 jar（`modImplementation files(...)`），不走仓库解析：
这台机器到 Modrinth CDN 很慢，而且离线构建更可复现。细节与更新方式见 `libs/README.md`。

### 三个必须记住的约束

1. **Loom 版本不能跟着前置升。** LDLib2 的 jar manifest 写着
   `Fabric-Loom-Version: 1.19.2`，Loom 读到"比我新"就拒绝 remap。而 Loom 1.19.x
   要 JVM 25 + Gradle 9.8+，本机是 Java 21。所以由 `tools/prepare-ldlib2.ps1`
   把那两行**构建信息**抹掉（运行时无用），Loom 停在 1.11.8 + Gradle 8.14.4。
2. **loader 必须钉死。** `fabric-language-kotlin` 1.14 会把 `fabric-loader` 拖到
   0.19.5，而 Loom 1.11.8 给 1.21.1 配的是 Mixin 0.8.7 —— 组合起来会在启动时炸
   `NoClassDefFoundError: org/spongepowered/asm/service/IAdviceProvider`。
   所以 Kotlin 留在 1.13 线（要求 loader ≥ 0.16.9），并在 `version-module.gradle`
   里用 `resolutionStrategy.force` 把 loader 钉回矩阵值。
3. **dev 运行要手动补 JiJ。** LDLib2 内部 JiJ 了 taffy / yoga 两个布局引擎。正式环境
   loader 会自动展开 `META-INF/jars/`，**dev 不会** —— 不加就是
   `NoClassDefFoundError: dev/vfyjxf/taffy/style/TaffyDisplay`。两个 jar 已从原件抽出放
   `libs/jij/`，用 `runtimeOnly files(...)` 加进 dev 类路径。

## 共享代码的规矩

- 共享代码 = **两端都会加载**的代码。客户端渲染、按键、HUD 一律挂到
  `LoseBloodClient` 下面，别在 `LoseBlood` 里 import 客户端类。
- 不要给客户端类加 `@Environment(EnvType.CLIENT)` 之外的"平台隔离"花样：
  Fabric 的约定就是入口分开 + mixin 配置里分 `mixins` / `client` 两个数组。
- 新增 Mixin：类放 `src/main/java/.../mixin/`，再写进 `lose_blood.mixins.json`。
  纯客户端混入写 `client` 数组，别写进 `mixins`。
- 依赖版本一律**写死**（不用 `latest.release`、不用 `-SNAPSHOT`）。

## 构建与运行

```bash
# 推荐入口（带网络修正，见下节"已知坑"）
powershell -File tools/gw.ps1 buildAll
powershell -File tools/gw.ps1 :1.21.1-fabric:build
powershell -File tools/gw.ps1 printMatrix
powershell -File tools/gw.ps1 runClient          # 默认版本客户端
powershell -File tools/gw.ps1 :1.21.1-fabric:runServer

# 等价的原生命令（网络不卡时同样可用）
./gradlew buildAll
./gradlew :1.21.1-fabric:build
```

`runServer` 第一次会停在 `You need to agree to the EULA`：`versions/*/run/eula.txt`
要自己写 `eula=true`，这一步由你自己决定，工程不代填。

## 这台机器上的已知坑

### 1. maven.fabricmc.net 有一个边缘 IP 被限速（最要命）

实测同一个文件：`104.21.33.240` 约 0.5–1 MB/s，`172.67.151.177` 只有 0–15 KB/s。
DNS 在两个 IP 间轮换，Gradle 撞上慢的那个就会「半小时还在下 1MB 的 jar」。
系统 hosts 要管理员权限，改不了，所以用 JDK 9+ 的 `-Djdk.net.hosts.file`
给 Gradle 守护进程一份私有 hosts：

- 生成者：`tools/gw.ps1`。它实测各 IP 速度，把快的写进 `gradle/hosts-zh.txt`。
- **这个文件是全量快照**：JDK 一旦指定 hosts 文件，文件里没列出的域名**不会回落
  DNS**，直接报 `Unable to resolve host X in hosts file`。所以 gw.ps1 在构建失败时
  会解析缺失域名、补进文件、自动重跑。
- 必须走 `JAVA_TOOL_OPTIONS`：写进 `org.gradle.jvmargs` 无效 —— Gradle 对 jvmargs 里的
  `-D` 是守护进程起来之后 `System.setProperty` 的，那时 `InetAddress` 已经初始化完了。

### 2. 其它下载源也要挑

- Gradle 发行包：`mirrors.cloud.tencent.com/gradle/` 能跑 25 MB/s，
  `services.gradle.org` 在这台机器上几乎不动。
- Modrinth CDN 约 50–100 KB/s，所以前置 jar 放进了 `libs/`。

### 3. PowerShell 5.1 读 UTF-8 无 BOM 的 .ps1 会炸

`tools/*.ps1` 必须存成 **UTF-8 with BOM**。没有 BOM 时 5.1 按 ANSI 解析，中文注释变
乱码，连字符串里的括号都会被误判成语法错误。改脚本后确认 BOM 还在。

### 4. `fabric.mod.json` 里出现 `$` 会被模板展开吃掉

占位符只认 `${version} ${minecraft_version} ${java_version} ${mixin_compat_level}`
四个名字，别在 json 里写别的 `${...}`。

## 验证清单（改动后自查）

- [ ] `powershell -File tools/gw.ps1 buildAll` 全绿，`versions/*/build/libs/` 里有 jar
- [ ] jar 里 `fabric.mod.json` 的 `version` 是 `0.1.0+<mc版本>`，不是 `${version}`
- [ ] jar 里 `lose_blood.mixins.json` 的 `compatibilityLevel` 是 `JAVA_xx`，不是 `${...}`
- [ ] `runServer` 日志里出现 `- ldlib2 <版本>`、`- lose_blood`、`LoseBlood 主入口已加载`
- [ ] 只改了某个版本时，`printMatrix` 里其它版本仍然在位
