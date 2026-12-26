# Rezeener 开发日志

> 记录 Rezeener 从需求评审到 v1.0.7 的功能改动、关键修复与遗留风险，供后续开发与多 Agent 协作查阅。
>
> 相关文档：[AGENTS.md](../AGENTS.md)（开发指南）、[BUILDING.md](BUILDING.md)（构建环境）、[歌词格式标准.md](歌词格式标准.md)（歌词写法）。

## 1. 当前状态

- 当前版本：**1.2.0 (versionCode 13)**，签名 release 包，应用内自动更新。
- 主分支：`main`（产品开发）；`master`（上游 Navic 同步基线）。
- 应用身份：`com.andy.rezeener`，应用名 Rezeener，deep link `rezeener://`。
- 代码基线：Navic（GPL-3.0）+ 自研功能，全部提交均有对应 commit 可回溯。

## 2. 功能改动记录

### 2.1 连接与离线

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| 双 URL 故障转移 | 主备地址登录回退、启动自动探测、手动切换、主备地址均可编辑 | 仅同一服务器双地址，不是多服务器聚合；切换依赖 ping 可达性 |
| 自动离线模式 | 网络+服务器可达性综合判断，失败 2 次防抖离线、单次成功恢复、每 60s 重试 | 与备用地址联动；网络抖动时可能有短暂误判 |
| 离线模糊搜索 | 离线自动切本地 Room 搜索，分词 AND、完全>前缀>子串排序 | SQL 预筛上限 500；`COLLATE NOCASE` 仅 ASCII；未做在线/离线混合搜索 |
| 离线下载体系 | 单曲/专辑/歌单/全库下载、自动离线、离线 scrobble 队列 | 全库下载对服务器与存储要求高 |
| 收藏集自动下载 | 「下载全部」后 pin，新增歌曲自动补下，删除下载即 unpin | 已删除收藏集的 pin 行未清理（无害跳过）；登出不清 pin；v3→v4 曾触发破坏性迁移，已补正式迁移并加孤儿恢复 |
| 下载记录恢复 | 启动时扫描 `filesDir/downloads`，按文件名（歌曲 ID）重建记录，幂等 | 中断下载留下的残缺文件可能被误认为完整；仅表为空时恢复 |
| 下载中心 | 已下载/下载任务双页签；合集与单曲分区、搜索、完整/部分筛选、进度、取消、失败重试及批量清理；复用 SongRow 与 CollectionSheet | 仅 pin 合集按专辑/歌单/最爱归组，全库逐曲下载仍归入单曲；元数据缺失项仍被过滤；单独删除、失败重试与大规模性能待回归 |
| 图片缓存浏览页 | 汇总+网格缩略图+单删+清空，Coil 缓存按 hash 枚举 | 删除文件绕过 journal，短期内总占用读数可能偏高（会自愈） |
| 歌曲/专辑封面缓存去重 | 歌曲在持久化和 API-only 入口统一使用非空专辑 `coverArtId`，歌曲自身 ID 作为回退；下载预取按有效 ID 共享任务；CacheDatabase v26 保存旧键映射并迁移 Coil 文件 | 统一后独立歌曲封面显示为专辑封面；冷缓存并发网络请求、Widget/Quick Play、不同质量和物理设备场景尚未验收 |

v1.3.0 发布结果：合并 `develop` 到 `main` 并保留 `develop` 分支，版本 `1.3.0`（versionCode 14），`chore: release v1.3.0` 提交为 `762e5abf8478a27ae099fa15cea9dd2b09762672`，`develop` 同步推送到 `6e37d352763694801ea9121192c0d6cc2fe8c915`。本地顺序执行 `:app:assembleDebug --offline --no-configuration-cache`（5m44s）与 `:app:assembleRelease --offline --no-configuration-cache`（12m59s）均成功；Release APK 为 `com.andy.rezeener`、`1.3.0 (14)`，17,273,573 字节，SHA-256 `5f0ef95377b0384ab5675edcc4f8c9d7adf5086aed79f925801e201c48f185a8`，签名证书 SHA-256 `8f294b8adbddad12997d8ebd3ab447f893182ead97e9ca3c75204eb574dad544` 与官方 v1.2.0 APK（下载校验 SHA-256 `41ded27d...` 一致）完全相同，`arm64-v8a` 与 `armeabi-v7a` 均含 `libffmpegJNI.so`。PR #2 非标签 Debug CI（run `51967305035`）中 FFmpeg 准备、原生工具安装、Debug 构建与 artifact 上传均实际执行成功；PR 自动随 `main` 快进推送关闭并标记 merged，`main` 与 `develop` 均已推送至 `Navic`。bbdc Android 11（SDK 30）模拟器用本 Release 覆盖安装官方 v1.2.0 后启动正常，登录与曲库（501 首歌曲、50 张专辑）保留，关于页显示 `Rezeener 1.3.0` 且 Check now 更新检查入口可点击，实际播放曲目时 MediaSession `state=3` 且进度从 6051 ms 推进到 12254 ms、媒体 AudioTrack 处于 started，R8 包下新下载中心页面正常打开，全程崩溃缓冲区无记录。标签 `v1.3.0`（注释标签剥离后指向 `762e5abf`）的 CI（run `51969991094`）中 `Prepare FFmpeg sources` 与 `Install native build tools` 成功，`Check release signing inputs` 因 Actions 四项签名 secrets 全部缺失而失败，Release 构建与上传跳过且未生成草稿资产；按限定回退用本地已验签 APK 经 GitHub API 创建草稿 `498576248` 并上传唯一资产 `Rezeener.apk`（资产 ID `947238362`），回下草稿复核 SHA-256/aapt/证书通过后发布，`draft=false`、`prerelease=false`。发布后匿名 `releases/latest` 返回 `v1.3.0`，标签指向 `762e5abf` 且仅含 `Rezeener.apk`；匿名 Range `bytes=0-1023` 返回 `302→206`、`Content-Range: bytes 0-1023/17273573` 及 `PK` 文件头；匿名完整下载的 SHA-256 与本地验签 APK 完全一致。未验证边界同下载中心记录（失败重试、单独删除、真机与万级性能）。

下载中心重构验证：在独立 worktree 中使用本机缓存的 Gradle 9.7.1 执行 `:app:assembleDebug --offline --no-configuration-cache`，初次成功构建 4m53s，宽屏返回修正后的最终构建 2m8s；wrapper 镜像补丁与 media3 均未提交。英文、简中、繁中各新增 23 个字符串，XML 解析及页面引用键检查通过。bbdc Android 11 / x86_64 模拟器覆盖安装后保留登录、曲库和当前播放，重启后已有下载保留。实际下载两曲专辑后显示 2 首 / 8.3 MB / 2/2 合集，展开、合集 Sheet、歌曲级搜索、无结果与部分筛选空态、任务空态均正常；MediaSession 实测 `Love` 进入播放状态。Dynamic 与 Cupertino、手机竖屏、Medium 横屏及 Expanded 双栏均已截图检查；Medium 单栏恢复返回键，Expanded 保留设置列表。清空全部下载经确认后恢复空态，存储页回到 0 首 / 0 MB，最终日志未见 AndroidRuntime 异常。任务页的进度/取消/失败重试、离线提示、单曲与合集单独删除、真实设备及万级下载性能尚未验收；合集与歌单元数据已改为批量查询，但当前仅做正确性检查，未形成大曲库性能结论。

下载中心合集交互补充验证（弹簧展开/内嵌层级/标题滚动）：合集改为单张 `DownloadedCollectionCard` 承载标题与 `AnimatedVisibility`（`expandVertically`/`shrinkVertically` + fade，spring 规格 `dampingRatio=0.8`/`MediumLow`），箭头旋转改用 `animateFloatAsState` spring；展开曲目置于内缩 `surfaceContainerLow` 圆角容器内并带 `Songs` 小节标题，专辑标题改用受 `marqueeSpeed` 控制的 `MarqueeText`。源码未再改动后执行 `:app:assembleDebug --offline --no-configuration-cache` 构建成功（约 5m），APK 覆盖安装至 bbdc Android 11 / x86_64 模拟器后实测：下载 `Chillhop Essentials - Fall 2016`（19/19）与 `Filthy Rhythm, Dirty Soul Mixtape Vol. 3`（14/14，标题 40 字符触发跑马灯）；连拍逐帧测量确认收起时箭头从约 90° 中间姿态平滑转至目标角度并稳定、卡片底部回到收起位置且内嵌曲目区移除（非瞬时增删节点），展开恢复 `Songs` 小节与曲目行；4 张间隔 3.2 秒的标题条截图像素差确认长标题文字往复滚动且左右渐隐正常。Dynamic 与 Cupertino 主题下展开卡片层级、配色均正常。测试后已通过“清空全部下载”确认框清理 33 首测试下载，存储页恢复 0 首 / 0 MB，主题恢复 Dynamic，模拟器临时倍率与显示设置已还原；本轮日志未见 Rezeener `AndroidRuntime` 崩溃。任务失败重试、单独删除与万级下载性能仍未在本轮覆盖（同上述边界）。

本次封面去重验证：`./gradlew :app:compileDebugKotlin --offline --no-configuration-cache` 与 `./gradlew :app:assembleDebug --offline --no-configuration-cache` 均通过。bbdc 模拟器从 v1.0.7 / CacheDatabase v24 逐级升级至 v26，50 个专辑、501 首歌曲及原有 92,939 条播放事件全部保留，启动后历史同步另有新增；475 组旧键映射中 165 个已有规范封面文件，迁移后旧歌曲键文件为 0。专辑列表、详情、正在播放、动态背景和系统通知均实际显示封面，播放后旧键仍为 0；专辑下载日志确认多首歌曲复用同一 `al-...` 缓存，测试下载及 pin 已清理。

### 2.2 播放与投屏

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| Crossfade 淡入淡出 | 双 ExoPlayer 腿 + ForwardingSimpleBasePlayer 包装器，等功率 cos/sin 渐变，等功率中点无凹陷 | shuffle 时副腿随机顺序独立生成（当前淡入曲正确，后续顺序可能不同）；焦点 duck 不完全对称；真机长期回归有限 |
| Crossfade 关键修复 | 修复换曲无声、首次正常后续失效、完全切换小声、音量卡 0 | 曾根因：主播放器 seek 被取消、副腿解析错误、线性渐变功率凹陷；均已修复并保留日志 |
| 均衡器 | 按 audio session 管理，淡变期间双腿 EQ 平滑过渡 | 淡变瞬间 outgoing 尾巴的 RG/EQ 有小幅差异可接受；额外修复了实例泄漏与模式切换不生效 |
| ReplayGain | track/album/dynamic 模式，双处理器各自应用 | 当前用户 RG 关闭，相关异常需持续观察 |
| Chromecast | Cast 按钮（无 GMS 时隐藏），`MediaSession.setPlayer()` 热切换，元数据完整 | 服务器必须对 Cast 设备可达；不投 `file://` 本地下载；投屏期间 shuffle/EQ/RG/crossfade 不生效；无 AirPlay（仅 Android） |
| 其它播放 | gapless、变速、睡眠定时、转码分网络、FFmpeg ALAC/FLAC 原生扩展 | MediaCodec 优先、FFmpeg 兜底；CI 已配置原生构建及缺库失败检查（远端流水线尚未运行）；Windows 未预构建 `android-libs` 时仍无 ALAC |

### 2.3 歌词

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| 逐字卡拉 OK | 方括号 `[mm:ss.mmm]` 与尖括号 `<mm:ss.xx>` 双格式解析，当前词放大+加粗+弹簧动画 | 行首/行内时间戳混合时的极端格式仍需真实曲库回归；动画刷新瞬间可能轻微错位 |
| 双语歌词 | `[tr]` 翻译行 + 可选 `[tr-lang]`，右下角浮动按钮，默认关闭翻译 | 同时间戳多行原唱会共享翻译；一行多条 `[tr]` 只取第一条；纯文本恰好以 `[tr]` 开头会误判 |
| 配对健壮性 | 精确匹配优先，其次 500ms 内最近匹配，孤儿翻译不再混进正文 | 手写时间戳偏差过大仍可能错配；无时间戳原文无法配对时按普通行保留 |
| 歌词缓存与刷新 | 歌词页新增刷新按钮，强制绕过缓存 | 其它歌曲/其它页面仍可能沿用缓存；旧缓存为 2 位毫秒格式，新写入为 3 位 |
| 歌词来源 | Subsonic / Lyrics+ / LRCLIB 多来源，缓存原始内容 | Lyrics+ 独有逐字 syllabus 与自研 words 结构不同，已做兼容；无 SRT 支持 |

### 2.4 发现、收藏与统计

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| Tuned In 为你调频 | 7 种混音（Right Now/Deep Cuts/Time Machine/Mix It Up/Favorites Radio/Genre Blend/Heavy Rotation），卡片定高 118dp 防跳动 | Right Now 依赖本地播放事件（新装库回退纯随机）；流派 LIKE 匹配有边界情况；`getSimilarSongsID3` 依赖服务端支持，失败回退随机 |
| 本地听歌统计 | 播放事件表+热力图+连续打卡+Top 榜（4 周/6 个月/全部），可清空并同步重置服务端游标 | 缓存库若被破坏性重建则统计丢失（非关键数据）；外部流缺元数据时显示兜底文案 |
| 年度总结 | 统计页入口、年度时长/歌手/歌曲、三类 Top 5、听歌天数、最活跃月份与历史年份；歌手按时长优先，歌曲按次数优先；支持 1080×1920 分享图、系统分享和保存 | 时长仍按有效播放对应的整曲时长估算；服务器不支持历史同步时仅覆盖本机及已同步记录；空数据与账号切换场景待回归 |
| 服务端播放历史同步 | 按服务端 ID 倒序分页和增量游标导入，同秒本地事件与服务端事件去重；手动同步先处理离线队列 | 模拟器启动已覆盖历史数据保留与新增导入；分页边界、账号切换和重复同步仍需回归 |
| 最爱页 | 新增底栏 tab，曲目/专辑/艺术家分段、完整排序、滑动操作、下载全部；后续整合为公共响应式组件，专辑/艺术家支持独立网格/列表模式 | 歌曲保持列表语义；滑动确认弹窗仍沿用原队列语义，共享元素与视图切换需真机回归 |
| 最爱排序扩展 | 曲目段新增标题、最近收藏；排序存独立 `starred*` 偏好 | 艺术家段受枚举限制仍只有 2 种；导航配置版本升级会重置自定义 tab 顺序 |
| 书签续播 | 服务端书签（可跨设备），保存/列表/恢复/删除 | 仅 Song 类型；位置≥时长会 clamp 到结尾；老服务器不支持书签端点时保存失败；暂无备注编辑 UI |
| 文件夹浏览 | 目录树逐级浏览、整目录播放/随机/入队、可配置 tab | 依赖服务器子目录 `mediaType`（老原版 Subsonic/Airsonic 可能解析失败）；文件夹曲目不进 Room，无星标/下载 |
| AudioMuse-AI | 通过 Navidrome `sonicSimilarity` 插件获取相似歌曲；新增 Room 本地缓存、离线/请求失败回退、已下载歌曲预取和缓存管理；数据库 v23→v24 有正式 Migration | 需服务端安装/启用插件并完成分析；无缓存离线时显示空态；预取覆盖与插件异常仍需真实服务器回归 |
| Google Assistant 语音 | App Actions：歌/专辑/艺术家精确匹配才播放，歧义落搜索页 | 语音链路需 Play 商店 Internal Testing 才能完整验证；歌单/流派未覆盖；冷启动 controller 连接有潜在竞态 |

年度总结验证：`:app:assembleDebug --offline --no-configuration-cache` 通过（复用主工作区 wrapper 镜像配置）；英文、简中、繁中 20 个新增资源均通过 XML、键和占位符检查。bbdc Android 11 模拟器覆盖安装保留 107,683 条基准播放事件，后续同步正常新增；实测 Dynamic/Cupertino、手机竖屏/横屏、2026/2025 切换、歌手详情、离线与系统分享。导出 PNG 为 1080×1920、495,270 字节，保存至 MediaStore 成功。v1.2.0 Debug 与 Release 构建均通过；Release 为 `com.andy.rezeener`、`1.2.0 (13)`，17,228,945 字节，SHA-256 `41ded27d199c1ee9d33630ea7cb351242d098c86c4e677bacbae91f6b0d1c0df`，签名证书与官方 v1.1.2 APK 一致，arm64-v8a 与 armeabi-v7a 均含 `libffmpegJNI.so`。模拟器从官方 v1.1.2 覆盖安装后登录、曲库和播放记录保留，实际播放歌曲，关于页显示 1.2.0，更新入口与年度总结正常，未发现 AndroidRuntime 异常。空数据、账号切换及真实多服务器历史覆盖仍需后续回归。

v1.2.0 发布结果：PR #1 已合并，非标签 Debug CI 的 FFmpeg 准备、原生工具安装、Debug 构建和 artifact 上传均成功。标签 CI 仅在签名预检因 `KEYSTORE` 缺失停止，FFmpeg 与原生工具准备成功，未执行 Release 构建或生成草稿；本次按限定回退使用本地已验签 APK。Release `489713439` 已发布，`draft=false`、`prerelease=false`，标签指向 `9e49402a345f962268c782c2865990aab2418014`，仅包含 `Rezeener.apk`。匿名 `releases/latest` 返回 v1.2.0；公开资产 Range 请求返回 `206` 和 `PK` 文件头，完整下载的 SHA-256、应用 ID、版本和证书均与本地验签产物一致。

### 2.5 更新、发布与工程

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| Rezeener 品牌化 | 新包名、新应用名、Rezeener (Dev)、新 deep link、关于页改新仓库 | 旧 Navic 身份可共存，需避免点错图标；代码内 package 仍为 `paige.navic`（不影响用户） |
| 签名与 release | 新 RSA 4096 位密钥库，keystore.properties 优先、环境变量回退，V2 签名 | **密钥库与 properties 必须备份**；PKCS12 的 store/key 密码需一致 |
| 自动更新 | 启动自动检查 + 关于页开关 + 手动「立即检查」 | 版本比较是数字拼接（1.0.x 可用，复杂语义版本可能误判）；GitHub 不可达时静默跳过 |
| 应用内下载安装 | 更新 Sheet 内下载 APK（进度/取消/重试），FileProvider 调起系统安装器 | 未做 ABI 选择（取第一个 .apk）；未授权未知来源时先跳授权页；失败回退浏览器 |
| 更新注册热修复 | 修复启动时 `NoDefinitionFoundException: UpdateManager`（曾丢失 Koin 注册） | 属回归问题，提交 `ad9cac3c` |
| 中文本地化 | 简中/繁中与英文基准全量对齐，含所有新功能词条；错译修正（封面直连→封面质量） | 其它 20+ 语言目录未逐个校对（以英文为回退） |
| 文档 | 中文 README、[AGENTS.md](../AGENTS.md)、[BUILDING.md](BUILDING.md)、[歌词格式标准.md](歌词格式标准.md)、本文档 | 上游 README 中针对 AI 的隐藏恶意注释已清除（其内容不实） |
| 多 Agent 协作约定 | 按层分工、共享文件避让、禁止并发 Gradle 构建、必须构建验证+中文词条+分功能提交 | 并发编辑仍需人工协调；增量编译脏缓存时需 `--stop`+清 `app/build/kotlin/compileDebugKotlin` |

### 2.6 界面、设置与发布整合（v1.0.7）

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| 最爱页组件归一 | 歌曲行改为填充可用宽度；专辑/艺术家改用公共 `ArtGrid` 与既有 Grid/List 组件，新增独立视图偏好，默认仍为网格 | 需回归手机/宽屏、共享元素、长按 Sheet 与视图偏好持久化 |
| 独立歌词设置 | 设置首页新增歌词页，集中管理来源、翻译、滚动、逐字/模拟效果、模糊、非活跃行与常亮；沿用既有偏好键 | 逐字子项依赖总开关；需用纯文本、逐行、逐字及 `[tr]` 歌词回归 |
| 设置信息架构 | 首页按界面、播放服务、数据系统分组；新增连接与同步入口；当前播放移除歌词及重复滑动开关；存储页聚焦离线与缓存 | 连接页仍兼作登录前网络配置入口，需同时验证登录路径和平板双栏返回行为 |
| 统一开发规范 | `AGENTS.md` 新增“界面与设置整合规范”，约束公共组件、响应式尺寸、视图模式、设置唯一归属、三语文案与验收矩阵 | 后续新增页面和设置项必须遵守，不能只依赖本次页面级修正 |
| 统一发布流程 | 构建产物统一为 `Rezeener.apk` / `Rezeener.fdroid.apk`；标签触发 CI 构建并生成草稿，Release 只附标准版；新增四项签名 secret 与 `keytool` 预检 | F-Droid 版保留为 Actions artifact，避免更新器取到错误变体；本地 wrapper 镜像补丁不提交 |

验证范围：`./gradlew :app:assembleDebug` 与 `./gradlew :app:assembleRelease` 均已通过；Release APK 已确认 `com.andy.rezeener`、`1.0.7 (9)` 和有效 V2 签名。三种目标语言资源均通过 XML 解析与新增键完整性检查；验证时无已连接 Android 设备，表中真机场景尚未执行。v1.0.7 标签 CI 因仓库未配置签名 secrets 而失败，最终按文档回退使用本地签名 APK 发布；后续标签会在构建前直接报告缺失项。

### 2.7 艺术家与歌曲元数据

**当前状态：代码完成；真实服务器与设备验收仍未全部完成。** 基础能力来自上游提交 `b03a3cfb`（多歌曲艺术家）和本地提交 `f87ba2ac`（艺术家分组），随后补齐显示回退、分组一致性、显式多语言别名和别名搜索。完整需求见根目录 `requirements.md` 的 2.11 节，工程门槛见 [开发标准](DEVELOPMENT_STANDARDS.md)。

| 功能 | 实现结果 | 验证边界与遗留风险 |
|---|---|---|
| 歌曲多艺术家与回退 | 保留结构化艺术家和逐个链接；公共 `appendArtists` 在空列表时保留原始署名，空 ID / `unknown artist` 仅显示文本；迷你播放器和歌曲详情使用共享显示规则 | 不按分隔符猜拆身份；真实合作歌曲、旧协议服务与空 ID 场景尚未实测 |
| 分组作品与查看全部 | 仓库集中聚合成员工专辑和歌曲并去重；列表 Sheet 复用规则；查看全部区分 `Albums` / `Participations`，旧 `ByArtist` 数据默认走兼容的 `All` | 大曲库下仍有逐成员查询，性能未验收；分组范围、空态和返回导航需设备回归 |
| 分组成员收藏 | 单条 SQL 原子更新所有成员本地状态，每个服务端 ID 分别创建同步动作 | 评分和成员级部分失败反馈仍未实现；离线恢复与服务器结果待验证 |
| 显式多语言别名 | 新增 `ArtistAliasEntity` / DAO，保存自定义名称和可选 BCP 47 标签；CacheDatabase 升级至 v25，带 v24→v25 正式 Migration、索引和导出 schema | 真实 v24 数据升级、唯一约束冲突和重启持久化仍需设备或迁移测试环境验证 |
| 语言选择 | 固定显示名优先；显式标签按语言、文字和精确标签评分，自定义标签有优先级；未标名称保留字符推断，成员和别名查询顺序稳定 | 未标简繁名称不能可靠自动区分，应由用户补标签；各 Locale 组合和长名称仍需回归 |
| 统一名称管理 | 所有艺术家均可进入管理对话框；支持固定/自动名称、别名增删改、主身份设置，单艺术家自动建立本地组；三语文案已补 | 无效标签使用现有分组错误提示；窄屏按钮布局、编辑冲突和返回行为需设备检查 |
| 在线与离线别名搜索 | 离线查询别名表；在线在服务端结果外补充本地别名与固定显示名命中，再按分组身份去重 | 真实在线服务、排序和重复结果仍需回归；搜索预筛上限和性能要求不变 |
| 拆组数据保护 | 多成员拆组时把自定义别名和固定显示名转移到主艺术家的单成员组；单成员别名组不显示拆组操作 | 缓存清理、导入导出和跨设备同步仍未实现；需要验证合并/拆组后的别名归属 |
| 原始数据保真 | 本地别名不改变原始服务端字段，歌词查询、scrobble 和播放事件继续使用原始名称 | 歌曲署名本地化、统计归集及系统媒体表面的统一身份解析仍待后续完成 |

验证结果：第一、第二阶段的 `:app:compileDebugKotlin` 与 `:app:assembleDebug` 均已通过；英文、简中、繁中 XML 均可解析，13 个新增资源键完整；SQLite 内存数据库已通过 v25 schema、同组不同语言别名和唯一约束冒烟检查；`git diff --check` 无错误。SQLite 冒烟检查不替代真实 Room v24→v25 升级测试。项目当前没有 `app/src/test` / `androidTest` 测试，不能把编译通过写成场景已验收；真实 Navidrome、旧协议服务、手机/宽屏、离线恢复和升级路径仍待执行。

下一阶段：统一歌曲署名、统计和系统媒体表面的身份解析，验收真实迁移及大曲库性能，再评估歌曲—艺术家关系表规范化和本地整理导入导出。

### 2.8 播放、收藏与设置界面修正（v1.1.0）

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| 最爱歌曲统计 | 歌曲分段底部复用详情页 `CollectionDetailScreenFooterRow`，显示歌曲总数与总时长，移除原顶部自定义统计以避免重复 | `:app:assembleDebug` 已通过；列表底部实际显示与长列表滚动仍需设备确认 |
| 横向歌曲 Grid 崩溃修复 | 艺术家和流派详情的横向 `SongRow` 显式设置 400dp 有限宽度，避免公共行改用 `fillMaxWidth()` 后收到无限宽度约束 | `:app:assembleDebug` 已通过；已安装 Debug 并实测 Adele 艺术家详情与国语流行流派详情，AndroidRuntime 无异常 |
| 播放队列与封面状态 | 同步解析队列、当前索引和当前歌曲，必要时从媒体项恢复封面 ID；封面分页仅在当前页有效时显示，集合导航避免重复入栈 | 长队列恢复、Cast 切换和连续滑动仍需设备回归 |
| 设置页底部间距 | 各设置页内容区增加底部 16dp 间距，避免最后一组贴底 | 手机/宽屏及不同主题下的视觉检查仍需补齐 |

**v1.1.0 发布验证**：顺序执行 `./gradlew :app:assembleDebug` 与 `./gradlew :app:assembleRelease`，分别耗时 7m27s、11m38s，均 `BUILD SUCCESSFUL`。Release APK 确认为 `com.andy.rezeener`、`1.1.0 (10)`，V2 签名证书 SHA-256 为 `8f294b8adbddad12997d8ebd3ab447f893182ead97e9ca3c75204eb574dad544`，与 v1.0.7 一致；APK SHA-256 为 `e2e39a03ee7a3f14a69d53bd91a39ff58d622688c67450860317eab338b448cc`。三种目标语言资源均可解析，除统一不翻译的 `app_name` 外无缺失或多余键；`git diff --check` 无错误。项目没有 `app/src/test` / `androidTest` 自动化测试，真实服务器、实机数据库迁移及部分界面场景仍按上表保留待验证。

发布前置检查确认 GitHub Actions 的 `KEYSTORE`、`KEY_ALIAS`、`KEY_PASSWORD`、`KEYSTORE_PASSWORD` 均未配置，因此本次按既定回退复用上述本地签名标准版 APK，不上传本机密钥，也不额外补发 F-Droid 产物。

### 2.9 封面缓存与播放历史（v1.1.2）

| 功能 | 结果 | 遗留风险/注意事项 |
|---|---|---|
| 歌曲/专辑封面去重 | 歌曲统一使用非空专辑 `coverArtId`，自身 ID 作为回退；下载预取按有效 ID 共享任务；CacheDatabase v26 迁移旧元数据和 Coil 文件 | 独立歌曲封面统一显示为专辑封面；冷缓存并发网络、Widget/Quick Play、质量和物理设备宽屏待回归 |
| 服务端播放历史修正 | 服务端 ID 增量游标、同秒事件去重、同步前处理离线队列、清空统计重置游标 | 分页边界、账号切换、重复同步和离线冲突仍需更多服务器数据验证 |

模拟器已完成 v1.0.7 / CacheDatabase v24 到 v26 的逐级升级：50 个专辑、501 首歌曲和原有 92,939 条播放事件全部保留；475 组旧封面键映射中 165 个已有规范文件，迁移后旧歌曲键为 0。专辑列表、详情、正在播放、动态背景、系统通知和专辑下载预取均已实际检查。

**v1.1.2 本地构建与验签**：顺序执行 `./gradlew :app:assembleDebug --offline --no-configuration-cache` 和 `./gradlew :app:assembleRelease --offline --no-configuration-cache`，分别耗时 2m8s、5m25s，均 `BUILD SUCCESSFUL`。Release APK 确认为 `com.andy.rezeener`、`1.1.2 (12)`，V2 签名证书 SHA-256 为 `8f294b8adbddad12997d8ebd3ab447f893182ead97e9ca3c75204eb574dad544`，与下载核验的 v1.1.1 正式版证书一致；APK SHA-256 为 `a43fd4c7f64d99d3408cdeddcdb23ad6b6797f8ed50246146b2ed61d470cd233`，大小 17,152,221 字节，ARM64/ARMv7 原生解码库齐全。三种目标语言各 634 个命名资源键一致，`git diff --check` 无错误。Actions 四项签名 secrets 预检均为空，本次按限定回退使用本地验签标准版 APK。

**v1.1.2 发布结果**：标签 CI 初次暴露 FFmpeg submodule 目录冲突和 SDK 初始化问题，已修复并确认对应步骤通过；最终仅在签名 secrets 检查停止，未进入 CI APK 构建，符合本地回退条件。最终标签指向 `bd60cd8d02beaec09ec6d58fc619666a3ca6392b`，本地验签 APK 通过 API 创建草稿、核对单一资产后发布。Release `480115583`（v1.1.2）仅包含 `Rezeener.apk`，`draft=false`、`prerelease=false`；latest 已返回 v1.1.2。公开资产 Range 请求返回 `206`、`Content-Range: bytes 0-1023/17152221`，1024 字节及 `PK` 文件头验证通过；随后完整下载公开 APK，SHA-256 与本地验签产物一致，并再次通过 `aapt` 和 `apksigner` 复核。

### 2.10 OriginOS 系统媒体能力预研

**状态：OriginOS 6 直接音源识别已实测受阻；优先待 OriginOS 7 真机验证，官方准入未申请；未修改代码。** 完整需求与验收矩阵见根目录 `requirements.md` 的 2.10.7—2.10.8。

当前实现已经具备基础媒体通知：`ExoPlaybackService` 使用 Media3 `DefaultMediaNotificationProvider`，`PlaybackMediaItemFactory` 提供曲名、艺术家、专辑、时长和封面，`ExoStateHolder` 提供随机与循环按钮，加上默认上一首、播放/暂停、下一首共五个操作。OriginOS 6 截图中的简化卡片符合系统标准媒体模板，不能把“已经显示通知和五项控制”写成视觉与进度适配完成。

| 预研项 | 官方资料结论 | 产品边界 |
|---|---|---|
| 标准通知 | [OriginOS 通知样式规范](https://dev.vivo.com.cn/documentCenter/doc/577) 定义封面、标题、艺术家/专辑及最多五个按钮，推荐标准样式 | 保留 Media3 / MediaSession，类原生通知、锁屏和 Android Auto 不回归 |
| 自定义通知 | [自定义通知适配规范](https://dev.vivo.com.cn/documentCenter/doc/901) 将媒体播放和进度提示列为禁止使用自定义通知的场景 | 不以 `RemoteViews` 自绘音乐卡或进度条绕过系统模板 |
| 原子岛音乐 | [原子岛功能介绍](https://www.vivo.com.cn/service/questions/all?categoryId=170&questionId=1864) 说明音乐通过原子随身听呈现，播放后回到桌面可唤起；原子岛不显示歌词 | 优先验证标准 MediaSession 的音源识别；锁屏按原子随身听卡片验收，不做岛上歌词 |
| 通用原子通知 | [原子通知技术规范](https://dev.vivo.com.cn/documentCenter/doc/896) 提供本地通知扩展、律动动画和进度模板 | 不能直接等同于音乐接口，不套用外卖、行程等实时任务模板模拟播放器 |
| 官方准入 | [原子通知接入指导](https://dev.vivo.com.cn/documentCenter/doc/894) 要求先上架 vivo 应用商店，再申请、评审、联调并逐步放量 | 是否申请另行决策，未获得准入前不承诺原子岛能力 |
| OriginOS 7 音源 | [OriginOS 官方微博](https://www.sina.cn/media/7506173780)在 2026-10-20 公布“控制中心 → 长按音乐播放控件 → 设置 → 更多设置 → 音源应用管理”的自定义入口 | 作为升级后的首选验证路径，不作为 OriginOS 6 已支持证据 |

2026-11-21 通过用户截图和只读 ADB 命令完成真机核实：

| 检查项 | 实测结果 |
|---|---|
| 设备与系统 | 用户提供机型为 vivo X100s；`ro.vivo.product.version=PD2359C_A_16.2.17.4.W10.V000L1`，`ro.vivo.os.build.display.id=OriginOS 6` |
| 原子随身听 | `com.vivo.musicwidgetmix` 版本 `6.2.7.2` |
| Rezeener MediaSession | 当前 `com.andy.rezeener.debug` 会话为 active，曲名、艺术家、位置、播放状态和队列均已发布；正式版与 Debug 均已安装 |
| 系统音源配置 | `settings get system musicwidget_list_pkg_type_key` 返回 `["com.spotify.music"]`；音源页面也未提供 Rezeener |

结论：标准 MediaSession 已正常注册，当前阻塞是 OriginOS 6 的系统音源准入，不是补充封面、时长或播放状态字段可以解决的问题。正式包名为 `com.andy.rezeener`，当前播放会话为带后缀的 `com.andy.rezeener.debug`，后续白名单或音源管理验收必须使用正式版，避免包名差异干扰结论。

后续路径：

1. **首选：OriginOS 7 升级验证**。[公开升级排期](https://news.qq.com/rain/a/20260916A0C41A00)中 X100s 位于 2026 年 11 月底批次，具体以设备推送为准。升级后通过官方微博所述音源应用管理添加正式版 Rezeener，再验收通知中心、返回桌面唤起、胶囊/展开卡、封面与曲目同步、播放控制和进度。
2. **OriginOS 6 官方准入**：若必须支持当前系统，本次检索未找到 vivo 公开的音乐专用 SDK 或自助加白文档，应通过 vivo 开发者渠道确认原子随身听的音乐专用适配方式，并评估商店上架、申请、需求/UI 评审和联调成本；不能直接把通用原子通知流程当作已开放音乐接口。

尚未验证：OriginOS 7 实际音源列表、系统媒体卡与原子随身听的视觉/进度及拖动能力、锁屏和原子岛表现。不得用 Root、Xposed、ADB 改白名单、伪造包名或私有反射替代产品适配；若后续需要厂商专有依赖，必须与普通版和 F-Droid 版隔离并保留标准通知回退。

本轮 ADB 仅执行 `getprop`、`settings get` 和 `dumpsys` 只读检查，未修改任何系统设置。未运行 Gradle，未申请官方权限、未发送邮件，也未执行系统升级。

## 3. 关键 bug 修复时间线

1. **Crossfade 初版**：换曲无声（音量卡 0）→ 修复暂停误判与赋值顺序，并加音量复位安全网。
2. **Crossfade 第二版**：首次正常后续直接切歌 → 根因副腿解析固定返回腿 B，改为按角色解析副腿，并加武装中途取消保护。
3. **Crossfade 第三版**：完全切换小声 → 根因线性渐变中点 -3dB 凹陷，改等功率 cos/sin；同步把 EQ 改为按会话双挂，消除拆装突变与实例泄漏。
4. **数据库升级**：下载记录被清空 → 根因 v3→v4 未写 Migration 触发破坏性重建，补正式迁移，并加孤儿文件恢复。
5. **双语歌词**：翻译按钮不显示且像默认开启 → 根因 `[tr]` 精确时间戳配对失败，改为 500ms 宽容配对并禁止孤儿翻译混进正文。
6. **更新启动崩溃**：`UpdateManager` 未注册 → 重新注册 Koin single，恢复启动与更新功能。
7. **Navidrome 增强误判**：`serverVersion` 含构建号（如 `0.64.2 (10114574)`）导致版本正则不匹配，增强被误禁、播放记录同步被禁用，已放宽版本解析（接受构建元数据）。
8. **ALAC 整专辑无声**：Redmi K30i 5G 的《Flower Dance》本地副本实测为 ALAC，系统无 ALAC 解码器且安装包缺 `libffmpegJNI.so`。补入 FFmpeg 6.0 原生库，将 MediaCodec 调整为优先、FFmpeg 兜底，CI 增加原生构建和 APK 缺库失败检查。隔离树 Debug/Release 构建通过；v1.1.1 (11) Release 为 `com.andy.rezeener`，17,135,873 字节，SHA-256 `3d0ee267e9c736f01fe50ff3a8baaca72f079691e3036f919244e0e047cf3b45`，证书与已发布 v1.1.0 一致。基于同一修复代码的预发布真机验证中，本地《Flower Dance》恢复声音且线控正常，进程确认打开原 M4A 并选中 `audio/alac`；已下载 FLAC《secret base ~君がくれたもの~ (10 years after Ver.)》正常播放，仍由 `c2.android.flac.decoder` 解码。因 Actions 签名 secrets 未配置，本次使用本地验签 APK 回退发布，未运行远端 CI。发布已完成：Release `470350201`（v1.1.1）仅包含 `Rezeener.apk`，标签与 `06bb0fa44917dbb5900e681fddf97876d2f92fa3` 对应，直接 API 查询确认 `draft=false`、`prerelease=false` 且 latest 为 v1.1.1。公开资产 Range 请求返回 `206`、`Content-Range: bytes 0-1023/17135873`，1024 字节及 `PK` 文件头验证通过。

## 4. 当前未决事项（后续优先处理）

1. **真机回归覆盖**：Cast 实机、语音助手完整链路、crossfade 长时间连续播放、百万级曲库搜索与统计性能尚需更多实机数据；本次最爱页视图切换、歌词设置和平板设置导航也需真机回归。
2. **下载中心后续回归**：下载页已按合集/单曲分组并重构双页签，任务失败重试、单独删除与万级性能待回归。
3. **历史配置兼容性**：`NavbarConfig.VERSION` 每次新增 tab 都会重置一次自定义底栏，可评估改成合并式迁移。

## 5. 发布与验证清单（每次发版沿用）

1. 更新 `versionName` / `versionCode`、开发日志与三语文案。
2. 顺序执行 `:app:assembleDebug` 与 `:app:assembleRelease`；含 FFmpeg 原生库时追加 `--no-configuration-cache`。验证 `Rezeener.apk` 的应用 ID、版本、签名及 `libffmpegJNI.so`。
3. 提交时排除本机 wrapper 镜像补丁；推送 `main` 和 `v<versionName>` 标签。
4. 等待标签 CI 构建标准版/F-Droid 版并创建草稿，核对资产和中文更新日志后正式发布。
5. 验证 `releases/latest` 返回新版本且资产可下载，确保应用内更新链有效。

具体命令、产物路径和 CI 回退规则统一以 [AGENTS.md 发布流程](../AGENTS.md#发布流程每次发版) 为准。

---

_本文档随代码演进持续更新；新功能请同时补充「结果」与「遗留风险」两列，便于后续 Agent 判断哪些能做、哪些需要谨慎。_
