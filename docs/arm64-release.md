# Halcyon ARM64 手机开发与打包

**日常反复装机用 Debug，阶段验收和准备发版用 Release。** 以下命令在 Halcyon 根目录的 PowerShell 中运行。

| 目的 | 本机命令 | 手机上的变化 |
|---|---|---|
| Debug 打包并安装 | `..\.tools\halcyon\Build-Halcyon.cmd :app:installDebug` | 安装或覆盖更新 Kano |
| Debug 只取 APK | `..\.tools\halcyon\Build-Halcyon.cmd` | 无 |
| Release 只取优化后的 APK | `.\scripts\build-arm64-release.cmd` | 无 |

**在手机上打开**　两种构建共用包名 `com.ella.music.kano` 和 [Kano 签名](local-signing.md)。安装完成后点同一个 Halcyon 图标，不会出现两个入口。签名一致且版本号允许时可直接覆盖安装，无需先卸载。官方版 `com.ella.music` 独立保留。

## Debug 日常开发

只检查代码能否编译时，运行以下命令，不生成 APK，也不连接手机。

```powershell
.\gradlew.bat :app:compileDebugKotlin -PellaAbi=arm64-v8a -PellaOriginOsTest=true
```

需要真机调试时，连接目标手机并确认已授权 USB 或无线调试，再使用表中的安装命令。安装完成后手动打开应用。只想取文件时，Debug APK 位于 `app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`。

本机的 `Build-Halcyon.cmd` 位于仓库外。其他电脑配置好下方工具链后，可直接用 Gradle 安装。只打包时把 `installDebug` 换成 `assembleDebug`。

```powershell
.\gradlew.bat :app:installDebug -PellaAbi=arm64-v8a -PellaOriginOsTest=true
```

## Release 验收与打包

### 版本递增

本分支从 **2.0.0**（`versionCode = 42`）起独立编号。发布新版本前，在 [app/build.gradle.kts](../app/build.gradle.kts) 中更新 `appVersionName`，并将 `versionCode` 递增。下一次修复版可用 `2.0.1`（43），新增功能可升到 `2.1.0`。同步上游时保留本分支的版本序列。日常调试和同版重打沿用当前版本号。

### 生成安装包

需要验证实际包体积、启动和播放体验时，运行以下脚本。它只生成安装包。要在手机上验收，将下方的短文件名 APK 传到手机并点开安装。

```powershell
.\scripts\build-arm64-release.cmd
```

脚本优先使用本机 `..\.tools\halcyon` 下已有的 JDK、Android SDK 和 Gradle 缓存。其他机器请准备 JDK 21、Android SDK 37.2、Build Tools 37 和 Git，配置好 `JAVA_HOME`、`ANDROID_HOME` 和 PATH。使用仓库自带的 Gradle Wrapper。首次构建可能需要联网下载依赖。

脚本检查 [Kano 共享调试签名](local-signing.md)，然后执行以下 Gradle 命令。

```powershell
.\gradlew.bat :app:assembleRelease -PellaAbi=arm64-v8a -PellaOriginOsTest=true
```

macOS 或 Linux 可将开头的 `.\gradlew.bat` 换成 `sh ./gradlew`。包名为 `com.ella.music.kano`，使用 `app/kano-debug.keystore`，仅供个人设备使用。请勿用此签名公开发布。

### Release 取包和核对

- Windows 脚本将安装包保存为 `../.tools/halcyon/releases/Halcyon-<版本号>.apk`，例如 `Halcyon-2.0.0.apk`。同一版本再次打包会更新这个文件。
- 直接运行 Gradle 时，安装包位于 `app/build/outputs/apk/release/app-arm64-v8a-release.apk`。
- 脚本打印字节数，达到 20,000,000 字节会提示。对比两次构建时请使用相同的架构和构建类型。

[Release 配置](../app/build.gradle.kts) 启用 R8、资源裁剪和 DEX 压缩。默认资源为简体中文，另保留英文和依赖库的简体中文资源。保留 MiSans、Inter 和 FFmpeg。日常调试用的 `assembleDebug` 和快速构建用的 `assembleFastRelease` 都没有开启这套完整优化。

如需检查签名与语言，在已配置 `ANDROID_HOME` 的 PowerShell 中运行以下命令。

```powershell
$apk = 'app\build\outputs\apk\release\app-arm64-v8a-release.apk'
$tools = Join-Path $env:ANDROID_HOME 'build-tools\37.0.0'
& "$tools\apksigner.bat" verify --verbose --print-certs $apk
& "$tools\aapt2.exe" dump badging $apk | Select-String '^(package:|native-code:|locales:)'
Get-FileHash -Algorithm SHA256 -LiteralPath $apk
```

确认签名验证通过，证书指纹与 [Kano 签名说明](local-signing.md) 一致，架构只有 `arm64-v8a`，语言包含默认、`en`、`zh-CN`。首次使用新版本时可在测试设备核对冷启动、语言切换、通知栏播放控制、MiSans 歌词排版和无损音频播放。

### Release 首次实测

以 `a465313` 和当时尚未提交的改动为基准，在独立目录对照同一份应用代码。两份均为 ARM64 Release，签名相同。文件缩小 6,226,880 字节，降幅 33.15%。

| APK 内的项目 | 优化前（字节） | 优化后（字节） |
|---|---:|---:|
| classes.dex | 9,600,076 | 4,785,854 |
| resources.arsc | 1,832,400 | 419,816 |
| 整个 APK | 18,786,509 | 12,559,629 |

两份包解压后的 DEX、字体及原生库逐字节一致。默认、英文、简体中文配置下的 4,741 条字符串逐项一致。这个对照只衡量安装包大小，不代表安装后空间或内存占用。
