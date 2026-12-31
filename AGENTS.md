# Halcyon Agent Notes

- 本地开发以功能精简和页面美化为主。优先使用 Compose Preview 和 Live Edit 验证界面。热更新不可用或改动超出其范围时，先做不生成 APK 的编译检查，并说明尚未在真机验证的部分。
- 仅在用户明确要求打包时才生成 APK 或 AAB（包括 Debug 和 Release）。日常调整和每批功能完成后都不自动打包或重装。真机调试沿用独立包名 `com.ella.music.kano`（通过 `-PellaOriginOsTest=true` 自动使用仓库内共享调试签名 `app/kano-debug.keystore`，见 `docs/local-signing.md`），不要再派生 `.preview` 等额外包名，保留官方版 `com.ella.music` 及其数据。
- 改动完成后记得更新 `CHANGELOG.md`（中英双语）与双语字符串资源（仅保留 2 个 locale：`values` 简体中文与 `values-en` 英文）。
- 本机仅检查编译可用 `.\gradlew.bat :app:compileDebugKotlin -PellaAbi=arm64-v8a -PellaOriginOsTest=true`。
- 日常真机调试用 Debug。用户明确要求打调试包时用 `..\.tools\halcyon\Build-Halcyon.cmd`，明确要求安装到手机时才追加 `:app:installDebug`。
- 阶段验收或发版明确要求打 ARM64 Release 包时，运行 `.\scripts\build-arm64-release.cmd`，不自动安装。详见 [Debug 与 Release 操作对照](docs/arm64-release.md)。
- 本分支从 2.0.0（版本代码 42）起独立递增。发布新版本时在 `app/build.gradle.kts` 同步更新 `appVersionName` 和 `versionCode`，同版重打不递增。
