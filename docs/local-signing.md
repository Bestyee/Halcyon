# 多机开发统一签名说明（`com.ella.music.kano`）

## 为什么需要这份配置

Android 要求同一个包名覆盖安装时签名必须完全一致。默认情况下，Gradle 的 `debug` 签名使用每台电脑各自生成的 `~/.android/debug.keystore`，会导致公司电脑和家里电脑打出的 `com.ella.music.kano` 签名不同、无法互相覆盖安装。

为了保证手机上**除官方原版 `com.ella.music` 外，只保留唯一一个二次开发版 `com.ella.music.kano`**，仓库内置了共享调试签名 [app/kano-debug.keystore](../app/kano-debug.keystore)。

## 自动生效机制

在 [app/build.gradle.kts](../app/build.gradle.kts) 中：

- 当传入 `-PellaOriginOsTest=true`（包名为 `com.ella.music.kano`）时，无论是 `debug`、`fastRelease` 还是 `release` 构建类型，都会自动使用 `app/kano-debug.keystore` 签名（如果文件不存在则回退到本机默认 `debug.keystore`）。
- 不传 `-PellaOriginOsTest=true` 时（官方上游包名 `com.ella.music`），签名逻辑完全不受影响，仍走本机 `debug.keystore` 或私有的 `release.jks`。

## 跨电脑操作步骤

### 1. 首次拉取（家里或公司任意电脑）

直接同步 Git 即可，无需手工复制 keystore：

```sh
git pull
```

确认文件存在：`app/kano-debug.keystore`。

### 2. 日常编译检查（不生成 APK）

- **macOS / Linux**：
  ```sh
  sh ./gradlew :app:compileDebugKotlin -PellaAbi=arm64-v8a -PellaOriginOsTest=true
  ```
- **Windows**：
  ```bat
  .\gradlew.bat :app:compileDebugKotlin -PellaAbi=arm64-v8a -PellaOriginOsTest=true
  ```

### 3. 日常安装 Debug 或打包 Release

下方命令会直接安装 Debug。只需 APK 或准备验收 Release 时，见 [Debug 与 Release 操作对照](arm64-release.md)。

明确需要安装真机包时，统一使用 `-PellaOriginOsTest=true`（不要再另起 `.preview` 等临时包名）：

- **macOS / Linux**：
  ```sh
  sh ./gradlew :app:installDebug -PellaAbi=arm64-v8a -PellaOriginOsTest=true
  ```
- **Windows**：
  ```bat
  .\gradlew.bat :app:installDebug -PellaAbi=arm64-v8a -PellaOriginOsTest=true
  ```

如需核对两台电脑使用的签名是否一致（不生成 APK）：

```sh
sh ./gradlew :app:signingReport -PellaOriginOsTest=true
```

检查输出中 `Config: kanoDebug` 对应的指纹是否一致：
- `SHA1`: `1F:C6:EB:38:CD:A6:71:E9:B3:3F:C2:99:0C:3A:4D:E0:D4:42:74:EF`
- `SHA-256`: `29:44:B9:51:D2:FB:34:80:15:46:DC:C5:1B:11:E7:81:EF:5A:2D:48:3F:64:E2:F5:90:F1:98:CD:38:8C:31:A8`

### 4. 清理历史临时预览包（一次性）

如果手机上此前因为签名冲突装过 `com.ella.music.kano.preview`（「Halcyon 预览」），确认不再需要其中数据后可直接卸载：

```sh
adb uninstall com.ella.music.kano.preview
```

卸载后手机上仅保留：
- `com.ella.music`（官方原版）
- `com.ella.music.kano`（唯一二次开发版，两台电脑随时无损覆盖安装）

## 安全边界说明

- `app/kano-debug.keystore` 仅用于个人开发调试包 `com.ella.music.kano`（标准调试口令 `android` / 别名 `androiddebugkey`），不包含任何账号、服务器配置或个人数据。
- 请勿将该证书用于公开渠道分发，也不要在手机上安装来源不明的 `com.ella.music.kano` 安装包。
- 仓库 `.gitignore` 仅放行 `app/kano-debug.keystore`，其他所有 `*.keystore` 和 `*.jks`（包括正式发布用的 `release.jks`）仍会被自动忽略。
