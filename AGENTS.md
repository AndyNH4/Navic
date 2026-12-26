# Rezeener 开发指南（供后续开发与多 Agent 协作）

> 本文件面向继续开发本项目的人与 AI 代理。先读这里再动手。

## 项目概述

Rezeener 是基于 [Navic](https://github.com/ssalggnikool/Navic) 深度定制的 Android 音乐客户端，服务端为 Subsonic / OpenSubsonic 兼容协议（Navidrome、gonic、LMS 等）。

- **分支**：`main` = 产品主分支（所有功能在此开发）；`master` = 上游 Navic 同步基线（用于定期合并上游更新）
- **应用身份**：`applicationId = com.andy.rezeener`，应用名 Rezeener（debug 加 `.debug` 后缀、应用名 Rezeener (Dev)）
- **版本**：语义化 `versionName` + 递增 `versionCode`（见 `app/build.gradle.kts`）
- **协议**：GPL-3.0，衍生分发需保留上游署名

## 技术栈

Kotlin（100%）+ Jetpack Compose（Material 3 Expressive）+ media3/ExoPlayer 1.11.1（**源码级集成**，见下）+ Koin 4（DI）+ Room 3（KSP）+ Ktor Client + Coil 3 + multiplatform-settings + kotlinx-serialization/datetime。

**没有传统 View/XML 布局**（XML 仅 manifest、widget、图标资源）。

## 目录结构（`app/src/main/kotlin/paige/navic/`）

- `ui/screen/`：约 25 个屏幕包（library、albums、artists、songs、playlists、genres、radios、starred（最爱）、search、nowPlaying、lyrics、queue、folder、bookmark、stats、tunedin、settings、login 等）
- `ui/component/`：自研组件库（common/layout/sheet/dialog/snackbar/toolbar）
- `ui/navigation/`：Screen 路由（Navigation 3 自定义 backstack + BottomSheetScene）
- `domain/manager/`：单例管理器（SessionManager、DownloadManager、ConnectivityManager、CastManager、UpdateManager 等）
- `domain/repository/`：数据仓库（Subsonic API + Room 组合）
- `domain/model/`：领域模型 + 设置枚举
- `data/database/`：Room 双库（CacheDatabase 元数据 / DownloadDatabase 下载）+ entity/dao/mapper
- `exoplayer/`：播放服务（ExoPlaybackService）、ExoStateHolder、impl/（CrossfadeEngine 等）
- `di/`：Koin 模块（ManagerModule、RepositoryModule、ViewModelModule、DatabaseModule）
- `shared/`：播放控制层（AndroidMediaPlayerViewModel、MediaPlayer）
- `widget/`：Glance 桌面小部件

## 关键架构约定（改动前必读）

1. **SessionManager.api 动态读取**：所有仓库/管理器都通过 `sessionManager.api.xxx` 在调用时取客户端（主备 URL 切换后自动生效），**不要**长期持有 client 引用。SessionManager 还支持 `activeInstanceUrl` / `isUsingBackupUrl` 状态流与 `checkAndFailover()`。
2. **播放层是双腿结构**：`CrossfadeEngine`（leading/standby 两腿）+ `CrossfadeForwardingPlayer`（ForwardingSimpleBasePlayer 包装器）。MediaSession 终身绑定包装器，**不要对包装器 seek/换绑**；换腿在引擎内部完成。音量渐变用等功率 cos/sin（不要用线性，会有 -3dB 中点凹陷）。
3. **投屏用 `MediaSession.setPlayer()`**：CastManager 在本机 ExoPlayer 与 RemoteCastPlayer 之间切换，MediaController 无感知。
4. **设置项**：`PreferenceManager` 的 `var x by preference(default)` 委托，新键追加到文件末尾（JSON 复杂类型用 `jsonPreference`）。**不要改已有键**。
5. **状态流**：用 Kotlin 显式后备字段语法 `val x: StateFlow<T>\n\tfield = MutableStateFlow(...)`。
6. **数据库**：Room 双库均配 `fallbackToDestructiveMigration(true)`。**加表/改表必须同时写 Migration 并注册**（`addMigrations(...)`），否则升级即清库（教训见 `fix: preserve downloads across database upgrades`）。
7. **字符串**：`values/strings.xml`（英文 Tab 缩进）+ `values-zh-rCN` / `values-zh-rTW`（4 空格）。**新功能必须同时补三种语言**。
8. **BuildInfo 在 `paige.navic.generated` 包**（不是 paige.navic）。

## 界面与设置整合规范

以下规则适用于新页面和对既有页面的修改，避免按功能迭代时再次产生一套页面一套样式：

1. **组件复用**：竖向专辑/艺术家/歌单网格统一使用 `ArtGrid` / `ArtGridItem` 或其领域包装组件；`ArtCarouselItem` 仅用于横向轮播。歌曲列表优先复用公共 `SongRow`，场景差异通过参数或轻量包装实现，禁止复制一套仅样式不同的歌曲行。
2. **响应式尺寸**：竖向媒体行默认填充可用宽度；网格列数必须服从手机 `gridSize` 或宽屏 `artGridItemSize`。新增页面不得使用固定 400dp 歌曲行、固定 150dp 网格卡片或无理由的固定两列布局。横向 `LazyGrid` 的宽度约束不受限，其中的歌曲行必须显式设置有限宽度（如现有 400dp 横向卡片），不能直接依赖 `fillMaxWidth()`。
3. **视觉与交互一致**：封面形状、字体、颜色、圆角和间距优先使用 `MaterialTheme`、`CoverArt` 与现有 defaults；同一实体的点击、长按、Sheet、星标、评分、下载和分享行为不因入口不同而改变。合理的详情页音轨序号等情境差异可以保留。
4. **视图模式**：支持网格/列表的资料库类页面使用 `ListViewMode` 和 `SortSheet` 的既有能力；特定页面的独立视图偏好只追加新键，不改写或复用会造成互相覆盖的已有键。
5. **设置唯一归属**：新增设置先归入设置首页的现有类别，同一偏好只保留一个设置入口；歌词相关选项统一进入独立“歌词”页，不再混入“当前播放”或“播放”。条件子项必须呈现真实依赖状态，并正确计算可见项的分段圆角。
6. **导航与文案**：新设置页同时注册路由和双栏 detail pane，验证手机返回与平板切换；新增或调整文案必须同步英文、简体中文、繁体中文，并让副标题准确反映页内能力。
7. **验收要求**：涉及媒体组件或设置信息架构的改动，至少验证手机与宽屏、网格与列表（若支持）、一种 Material 与一种非 Material 主题，以及相关偏好的重启持久化。

## 构建与环境

- 命令：`./gradlew :app:assembleDebug`（debug）/ `:app:assembleRelease`（签名 release）
- 详细环境说明见 [docs/BUILDING.md](docs/BUILDING.md)：JDK 21 工具链路径（`org.gradle.java.installations.paths`）、`platforms;android-37.0`、Gradle 腾讯镜像、阿里云 Maven 镜像 init 脚本（`GRADLE_USER_HOME/init.d/`）、androidx-media 子模块经 ghproxy 镜像取 tarball、FFmpeg C 库在 Windows 下需使用 Linux/WSL/Docker 预构建（`decoder_ffmpeg/build.gradle.kts` 有补丁，**不要回滚**）；CI 自动构建并检查 `libffmpegJNI.so`
- **不要修改**：`gradle/wrapper/gradle-wrapper.properties`（本机镜像补丁，不提交）、`androidx-media/`（media3 fork 源码目录，不是 git 仓库）；含 FFmpeg 原生库的构建须追加 `--no-configuration-cache`，其自定义 `Exec` 任务与配置缓存不兼容
- 并行构建会抢 Gradle 锁并可能产生脏缓存，**不要并发跑多个 Gradle 构建**；出现莫名编译错误时先 `--stop` 再清 `app/build/kotlin/compileDebugKotlin`

## 发布流程（每次发版）

默认使用**标签触发 CI、草稿审核后发布**。每次发版必须完整执行以下检查，不得把上一次的环境、签名或验证结果当作本次结果。

### 1. 发布前检查

1. **核定范围**：先运行 `git status -sb`、`git diff --stat` 和 `git diff --check`，确认本次包含哪些功能和文档，不得未经核对直接 `git add .`。本机 `gradle/wrapper/gradle-wrapper.properties` 镜像补丁、密钥库、凭证和构建输出不得提交。根目录 `requirements.md` 不属于 Navic 仓库，不能声称它已随 Navic 发布。
2. **核对远端与版本**：确认 `main` 与 `Navic/main` 的基线一致，目标标签在本地和远端均不存在；推送目标是 `Navic`（`AndyNH4/Navic`），不是上游 `origin`。按语义化版本更新 `app/build.gradle.kts` 的 `versionName`，并递增 `versionCode`，同步更新 `docs/DEVELOPMENT_LOG.md` 与本文件状态。
3. **检查文案与状态**：英文、简中、繁中 XML 均可解析，新增功能键完整；`app_name` 统一不翻译，不作为缺失项。构建通过、真机已验证和已发布必须分别记录，未执行的真实服务器、迁移或设备场景不得写成已验收。
4. **预检签名与发布渠道**：只检查 `keystore.properties`、`rezeener-release.keystore` 是否存在，不输出内容。通过 GitHub API 检查 Actions secrets 的名称是否包含 `KEYSTORE`、`KEY_ALIAS`、`KEY_PASSWORD`、`KEYSTORE_PASSWORD`，不得读取或打印 secret 值。`gh` CLI 不是必需条件；没有时使用 GitHub API 和现有凭据，不在日志中输出 token。

### 2. 本地构建与验签

1. 顺序运行 `./gradlew :app:assembleDebug` 和 `./gradlew :app:assembleRelease`，**不得并发运行 Gradle**。本机冷启动、依赖解析和 R8 可能分别耗时数分钟到十余分钟，每个构建任务预留至少 30 分钟；只显示 `Starting a Gradle Daemon` 不等于代码编译失败。超时后先确认旧任务已结束并用 `./gradlew --status` 检查，再决定是否重试。
2. Release 产物为 `app/build/outputs/apk/release/Rezeener.apk`。用 `aapt dump badging` 验证 `applicationId = com.andy.rezeener`、目标 `versionName` 和 `versionCode`，用 `apksigner verify --print-certs` 验签。**证书 SHA-256 必须与上一正式版一致**，不一致时停止发布并检查密钥库，不得作为更新包推出。记录本次 APK 的 SHA-256 和文件大小。
3. 构建后再次检查 `git status` 和新增文件，排除构建输出、临时日志及调试文件。项目没有自动化测试时，只能写构建和实际执行过的检查通过，不能声称全部场景已验收。

### 3. 提交、推送与网络异常

1. 按功能拆分英文 Conventional Commits，再创建独立 `chore: release v<versionName>` 提交。推送 `main` 后创建并推送 `v<versionName>` 标签；不得在构建或验签失败时打发布标签。
2. 网络重试前分别检查本地提交/标签和远端 `main`/标签，确认上一次停在哪一步，**不得盲目重复整条命令**，避免重复标签、重复 Release 或重复资产。
3. `github.com` HTTPS 不可达但 `api.github.com` 可用时，可使用 GitHub 官方 SSH 通道。主机密钥必须来自 `https://api.github.com/meta` 并核对指纹，使用临时 `known_hosts` 后删除；禁止关闭主机密钥验证，禁止通过第三方代理推送或向第三方域名发送 GitHub 凭据。

### 4. CI 草稿与限定回退

- **正常路径**：四项签名 secrets 均有效时，标签触发 `.github/workflows/build.yml`，构建标准版与 F-Droid 版并创建同标签草稿。Release 只附标准版 `Rezeener.apk`；`Rezeener.fdroid.apk` 仅保留为 Actions artifact。检查 CI 和草稿资产后整理中文更新日志并正式发布。
- **限定回退**：仅当签名 secrets 缺失或 CI 发布渠道不可用时，复用第 2 步已验签的本地 APK，通过 GitHub API 创建同标签草稿并上传 `Rezeener.apk`，再正式发布。不得上传本机密钥到 GitHub 或第三方，除非用户另行明确授权。回退不补发 F-Droid 产物。
- **禁止掩盖构建失败**：若 CI 因编译、测试、Lint、APK 构建或其他业务任务失败，先查明并处理原因，不得直接上传本地 APK 绕过。secrets 已存在但无效时应修正配置，不按缺失回退。手动上传前必须检查草稿及现有资产，不得重复上传同名 APK；CI 已产出资产时不得再走本地回退。

### 5. 正式发布与发布后验证

1. 发布前确认中文更新日志包含功能、修复、验证证据和未验证边界；OriginOS 等预研内容不得写成已支持功能。
2. 发布后确认 `https://api.github.com/repos/AndyNH4/Navic/releases/latest` 返回目标版本，`draft=false`、`prerelease=false`，且只有预期的 `Rezeener.apk`。应用内更新依赖该接口。
3. 对公开资产执行 Range 下载（如 `bytes=0-1023`），确认返回 `206`、文件大小一致且 APK/ZIP 文件头为 `PK`，不能只检查 Release 页面存在。
4. 在 `docs/DEVELOPMENT_LOG.md` 记录构建、验签、CI 或回退路径、发布结果和未验证项。删除临时 `known_hosts` 等文件，最终 `git status` 应只剩明确保留的本机改动。

## 多 Agent 协作建议

- **按层分工，避免文件交叉**：播放器引擎层（exoplayer/）/ 歌词管线（domain/parser、ui/screen/lyrics/）/ 数据库（data/database/）/ 设置页（ui/screen/settings/）/ 导航与 DI（di/、App.kt、Screen.kt）分别派给不同 agent
- **共享文件**（PreferenceManager、strings.xml、Screen.kt、App.kt、DI 模块、SongDao 等）尽量只让一个 agent 改；英文 strings 与中文 strings 可由不同 agent 处理
- 子代理只读参照其他仓库（如 substreamer）时，**不要修改参照仓库**
- 每个任务结束必须 `./gradlew :app:assembleDebug` 验证 + 中文词条补齐 + 按功能拆 commit（英文 conventional commits）
- 真机验证优先；无真机时至少做解析器/迁移等可本地自验的部分

## 当前功能状态（截至 v1.3.0）

另见：[开发日志](docs/DEVELOPMENT_LOG.md)（逐项改动结果与遗留风险）与 [开发标准](docs/DEVELOPMENT_STANDARDS.md)（完成定义、代码/数据/UI/验证/交付标准）。

- **连接**：主备双 URL 故障转移、启动自动探测、服务器不可达自动离线/恢复、代理/自定义头/SSL；连接与同步设置集中管理
- **播放**：双腿 crossfade（等功率）、均衡器（按会话双挂）、ReplayGain、变速、睡眠定时、FFmpeg ALAC/FLAC 原生解码（MediaCodec 优先、FFmpeg 兜底；需 `android-libs`，CI 自动构建）
- **投屏**：Chromecast（setPlayer 热切换）
- **离线**：离线下载/全库下载、离线模糊搜索、收藏集 pin 自动下载新增歌曲、孤儿下载记录恢复；下载中心按合集/单曲与任务分页，支持搜索、完整/部分筛选、进度/重试及批量清理，合集 spring 展开收回、内嵌曲目区与长标题滚动；歌曲/专辑封面缓存去重与 CacheDatabase v26 迁移已在模拟器验证，冷缓存并发下载与小组件待回归
- **浏览**：专辑/艺术家/曲目/歌单/流派/电台/文件夹/最爱（分段+排序+滑动+下载全部）；最爱专辑/艺术家支持独立网格/列表模式并复用公共响应式组件
- **艺术家元数据**：歌曲/专辑多艺术家字段与逐个导航、合作艺术家开关；MusicBrainz ID 自动/手工艺术家分组；自定义 BCP 47 多语言别名、固定/自动显示名、主身份管理、在线/离线别名搜索及 CacheDatabase v25 迁移已随 v1.1.0 发布，真实服务器、迁移与设备验收仍在继续。旧服务器回退、分组作品查询、查看全部及成员收藏已补强；歌曲署名本地化、统计和系统媒体表面的统一身份解析仍待补齐。需求见根目录 [requirements.md](../requirements.md) 的 2.11 节
- **发现**：Tuned In 7 种混音、AudioMuse-AI 相似推荐（本地缓存、离线回退、已下载歌曲预取与缓存管理）
- **统计**：本地播放事件热力图、连续打卡、Top 榜；服务端播放历史按 ID 增量同步与同秒去重；年度总结（年度时长、年度歌手/歌曲、Top 5、历史年份、最活跃月份与 1080×1920 分享图）
- **歌词**：逐字卡拉 OK（方/尖括号两种格式）、`[tr]` 双语（宽容配对 + 强制刷新）、逐字放大；独立歌词设置页管理来源、翻译和动态效果
- **其他**：书签续播（服务端）、语音搜索、响应式桌面小组件（正在播放/队列/快捷播放）、Android Auto、完整简繁中文
- **系统媒体预研**：OriginOS 6 标准通知模板与原子随身听准入已实测，当前系统音源不识别 Rezeener；优先等待 OriginOS 7 音源管理验证，不代表已支持原子岛
- **更新**：GitHub Releases 自动/手动检查 + 应用内下载安装

## 歌词格式标准

见 [docs/歌词格式标准.md](docs/歌词格式标准.md)：逐字用行内时间戳（方/尖括号），翻译行 = 同时间戳 + `[tr]` 前缀 + 可选 `[tr-lang]` 文件头。music-tag-web 直接按此写即可。
