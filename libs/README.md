# libs/ —— 离线前置 jar

放这里的东西**进仓库**：这台机器访问个别 CDN 很不稳定，构建必须能离线跑通。

## ldlib2-fabric-1.21.1-2.2.42.jar

| 项 | 值 |
|---|---|
| 是什么 | LDLib2（LowDragLib2）的 Fabric 版：UI / 渲染 / 粒子 / 数据同步库 |
| mod id | `ldlib2`（Fabric 版与 NeoForge 版同 id） |
| 来源 | Modrinth 项目 `ldlib2-fabric`，版本 `2.2.42+fabric-1.21.1` |
| 直链 | https://cdn.modrinth.com/data/1vCQ2hBw/versions/bUfkP0ha/ldlib2-fabric-1.21.1-2.2.42.jar |
| 协议 | LGPL-3.0（只是依赖，不修改、不打包进自己的 jar） |
| 已处理 | `tools/prepare-ldlib2.ps1` 抹掉了 manifest 里的 `Fabric-Loom-Version` / `Fabric-Gradle-Version` |

### 为什么不用 Maven 坐标

官方文档给的是 `com.lowdragmc.ldlib2:ldlib2-neoforge-<mc>`，FirstDark 的 snapshots
仓库里只有 NeoForge 版和 compose 版，**没有 fabric 版**。Fabric 版只发在 Modrinth，
`https://api.modrinth.com/maven` 代理也能解析（`maven.modrinth:ldlib2-fabric:<version>`），
但在这台机器上会吃 CDN 的限速。

### 为什么选 2.2.42 而不是 2.2.46.a

`2.2.46.a` 属于 alpha 版，fabric-loader 的版本解析器读不了（`2.2.46.a` 不是合法 semver），
导致 `depends.ldlib2` 的版本区间永远匹配失败，游戏直接拒绝启动并报
"更到 2.2.46 才能用"。2.2.42 是正式版，能被正常解析。

## libs/jij/taffy-1.1.5.jar、yoga-1.0.0.jar

LDLib2 的 `META-INF/jars/` 里 JiJ 了这两个布局引擎，是从上面那个 jar 原样抽出来的。

## libs/jij/fiber-0.23.0-2.jar

帕秋莉手册（Patchouli）JiJ 的配置库，从 `Patchouli-1.21.1-93-FABRIC.jar` 的
`META-INF/jars/` 里原样抽出。缺了它 Patchouli 的入口会炸
`NoClassDefFoundError: io/github/fablabsmc/.../ConfigType`。

**只用于 dev 运行**：正式环境 loader 会自己展开 JiJ，dev 环境不会 —— 不加就会在
LDLib2 入口炸 `NoClassDefFoundError: dev/vfyjxf/taffy/style/TaffyDisplay`。
所以 `build.gradle` 里用 `runtimeOnly files(...)` 加它们，不打进我们的 jar。

## 更新前置的步骤

1. 从 Modrinth 取新的 `ldlib2-fabric-<mc>-<version>.jar` 放进本目录，删掉旧的；
2. `powershell -File tools/prepare-ldlib2.ps1`（抹 Loom 版本标记，幂等）；
3. 如果新版 JiJ 的库版本变了，从新 jar 的 `META-INF/jars/` 重抽到 `libs/jij/`，
   改 `build.gradle` 里的 `runtimeOnly files(...)` 文件名；
4. 改 `versions/<版本>/gradle.properties` 的 `ldlib2_version` / `ldlib2_jar`，
   以及 `src/main/resources/fabric.mod.json` 里 `depends.ldlib2` 的区间；
5. `powershell -File tools/gw.ps1 buildAll`，再 `runServer` 确认日志里有 `- ldlib2 <新版本>`。
