# Rezeener 构建环境说明（Windows / 国内网络）

Navic 在本机编译需要以下一次性环境配置。2026-11 发布 v1.1.0 时实测 Debug 为 7m27s、Release 为 11m38s；冷启动和 R8 可能更慢，构建任务应预留至少 30 分钟。

## 1. Gradle 发行版镜像

GitHub 直连不可用时，`services.gradle.org` 会跳转到 GitHub 导致 wrapper 下载失败。

- 已改（**本地改动，勿提交**）：`Navic/gradle/wrapper/gradle-wrapper.properties`
  `distributionUrl=https\://mirrors.cloud.tencent.com/gradle/gradle-9.7.1-bin.zip`

## 2. JDK 21 工具链

项目要求 Java 21 工具链（Gradle 守护进程本身跑在 Java 26 没问题）。

- 已安装 Temurin JDK 21 到 `C:\dev\jdks\jdk-21.0.12.1+1`（TUNA 镜像下载）
- 已写入 `E:\GradleUserHome\gradle.properties`（注意：本机 GRADLE_USER_HOME 是 `E:\GradleUserHome`，不是 `~/.gradle`）：
  `org.gradle.java.installations.paths=C:/dev/jdks/jdk-21.0.12.1+1`

## 3. Maven 阿里云镜像

- 已建全局 init 脚本 `E:\GradleUserHome\init.d\aliyun-mirrors.gradle`：把阿里云 google/central/gradle-plugin/public 镜像插到所有仓库列表最前（含 included build），原仓库保留为回退。

## 4. Android SDK

Navic 的 `compileSdk = 37`，对应包名是 `platforms;android-37.0`（新命名）。已通过 sdkmanager 安装：

- `platforms;android-37.0`、`build-tools;37.0.0`（另已有 35/36、NDK 28.2.13676358、CMake 3.22.1）

**如果 AGP 日志反复刷 "Still waiting for package manifests to be fetched remotely"**：就是缺 SDK 组件在尝试后台下载，用 sdkmanager 手动装即可。

## 5. androidx-media 子模块（media3 fork）

GitHub 不可达时的获取方式（当前工作区已就位）：

```bash
# 按 .gitmodules 锁定的 SHA 下载源码包（ghproxy 镜像）
SHA=f91dcba7fcad0cbf36a06e0d66aa13aa2856a6d2
curl -sL -o /tmp/media3.tar.gz "https://ghproxy.net/https://github.com/Nightdavisao/android-media3/archive/$SHA.tar.gz"
tar -xzf /tmp/media3.tar.gz -C Navic/androidx-media --strip-components=1
```

注意 `git submodule` 的名字是 `media3`（不是路径名 androidx-media）；直接用 git 克隆需先 `git config submodule.media3.url <镜像URL>`。

## 6. FFmpeg 原生解码的说明

- `androidx-media/libraries/decoder_ffmpeg/build.gradle.kts` 已打补丁：只有存在 FFmpeg 源码或预编译库时才走原生构建（官方脚本不支持 Windows）。
- CI 会获取 FFmpeg `release/6.0`，使用 NDK `28.2.13676358` 和 CMake `3.22.1` 为 `armeabi-v7a`、`arm64-v8a`、`x86`、`x86_64` 构建 FLAC/ALAC 解码库，并检查 APK 是否包含 `libffmpegJNI.so`；缺库时构建直接失败。
- Windows 本地如需 ALAC，先在 Linux/WSL/Docker 环境按原脚本构建，输出到 `src/main/jni/ffmpeg/android-libs` 后 Gradle 即会启用原生模块。
- Media3 的 FFmpeg `Exec` 任务与 Gradle 配置缓存不兼容；含原生库的本地及 CI 构建须追加 `--no-configuration-cache`，不能通过修改 `androidx-media` 来绕过。
- 未生成 `android-libs` 的本地构建仍不含 `libffmpegJNI.so`，此时 `FfmpegLibrary.isAvailable()` 为 false，只能播放系统 MediaCodec 支持的格式。

## 7. 构建与安装

```bash
cd Navic && ./gradlew :app:assembleDebug
# APK: Navic/app/build/outputs/apk/debug/Rezeener.apk
adb install -r Navic/app/build/outputs/apk/debug/Rezeener.apk
```

## 8. Release 构建与签名

- 应用身份：`applicationId = com.andy.rezeener`（与 Navic 官方版可共存安装），应用名 Rezeener（debug 为 Rezeener (Dev)），deep link scheme `rezeener://`；版本号与递增的 `versionCode` 以 `app/build.gradle.kts` 为准。
- **签名密钥库**：`Navic/rezeener-release.keystore`（4096 位 RSA，有效期 30 年），凭证在 `Navic/keystore.properties`——两个文件都已 gitignore，**务必自行备份到安全位置**，丢失将无法发布同一应用的更新。
- 构建（release 默认 R8 全量混淆 + 资源压缩，首次较慢）：

```bash
cd Navic && ./gradlew :app:assembleRelease
# 签名 APK: Navic/app/build/outputs/apk/release/Rezeener.apk
```

- 签名配置优先读 `keystore.properties`，也兼容 CI 环境变量（`SIGNING_STORE_FILE` / `SIGNING_STORE_PASSWORD` / `SIGNING_KEY_ALIAS` / `SIGNING_KEY_PASSWORD`）。
- 同时验证身份、版本和签名，并与上一正式版比较证书 SHA-256：

```bash
"/e/Android/Sdk/build-tools/37.0.0/aapt.exe" dump badging app/build/outputs/apk/release/Rezeener.apk
"/e/Android/Sdk/build-tools/37.0.0/apksigner.bat" verify --print-certs app/build/outputs/apk/release/Rezeener.apk
sha256sum app/build/outputs/apk/release/Rezeener.apk
```

- 正式发布默认走标签触发 CI、草稿审核后发布；签名 secrets 缺失或发布渠道不可用时才使用本地签名 APK 回退。标准版与 F-Droid 产物名分别为 `Rezeener.apk` 和 `Rezeener.fdroid.apk`，Release 只附标准版。完整步骤和回退边界见 [AGENTS.md](../AGENTS.md#发布流程每次发版)。

## 9. 发布常见故障处理

| 现象 | 处理规则 |
|---|---|
| 长时间只有 `Starting a Gradle Daemon` 或任务约 5 分钟超时 | 不把它当成代码错误，不并发重启；每个构建预留至少 30 分钟，旧任务结束后用 `./gradlew --status` 检查再重试 |
| 标签 CI 在 `Check release signing inputs` 失败 | 发布前只读取 secret 名称预检；缺失时使用已验签的本地 APK 回退，不上传本机密钥，也不重复等待同一失败任务 |
| 本机没有 `gh` CLI | 使用 GitHub API 和已有凭据完成草稿、上传、发布及验证，不为发布临时引入新依赖，不输出 token |
| `github.com:443` 不可达，但 `api.github.com` 可用 | 可使用 GitHub 官方 SSH；从官方 `/meta` 获取主机密钥并核对指纹，临时 `known_hosts` 用后删除。禁止关闭主机验证或经第三方代理推送 |
| 推送、打标签或上传中断 | 先查本地提交/标签、远端分支/标签、Actions 和草稿资产，再从断点继续，不盲目重复整条发布命令 |
| 新 APK 证书与上一正式版不同 | 立即停止发布并检查密钥库；不得让用户遇到无法覆盖安装后才处理 |
| 草稿已有 APK 或 CI 已上传资产 | 先核对名称、大小和来源，不重复上传；Release 只保留 `Rezeener.apk`，F-Droid APK 只作 Actions artifact |
| 根目录 `requirements.md` 需要同步 | 它不在 Navic Git 仓库中，不能随 Navic 提交或 Release 发布；交付说明必须单独注明，不得写成已同步 |
