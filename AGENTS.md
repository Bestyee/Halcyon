# Halcyon Agent Notes

- 本地开发以功能精简和页面美化为主。优先使用 Compose Preview 和 Live Edit 验证界面。热更新不可用或改动超出其范围时，先做不生成 APK 的编译检查，并说明尚未在真机验证的部分。
- 仅在用户明确要求打包时才生成 APK 或 AAB（包括 Debug 和 Release）。日常调整和每批功能完成后都不自动打包或重装。真机调试沿用独立包名 `com.ella.music.kano`，保留官方版及其数据。
- 改动完成后记得更新 `CHANGELOG.md`（中英双语）与所有 `values-*` 字符串资源（共 10 个 locale:values、values-en、values-zh-rTW、values-ja、values-ko、values-de、values-fr、values-ru、values-tr、values-ar)。
- 本机仅检查编译可用 `.\gradlew.bat :app:compileDebugKotlin -PellaAbi=arm64-v8a -PellaOriginOsTest=true`。
