# 构建说明 / Building

## 环境要求
- JDK 17
- Android SDK（compileSdk 34），`ANDROID_HOME` 或 `local.properties` 的 `sdk.dir`
- Gradle 8.3（仓库自带 wrapper）

## 构建
```bash
./gradlew :tv:assembleDebug
```
产物在 `tv/build/outputs/apk/debug/`。依赖仓库在 `settings.gradle.kts`：google()、mavenCentral()、JitPack（NextLib）。首次构建需联网拉依赖。

工程结构：`:tv` 是 TV 应用模块（入口、manifest、TV 主题素材），与 `:core` 共享底盘；`app/src` 是与手机极播共用的播放底盘源码（TV 改动以 isTv 门控），由 :tv 的 sourceSets 直接引用。预编译原生库在 `app/src/main/jniLibs/arm64-v8a/`，构建不需要 NDK。只发布 arm64-v8a。

## 正式签名
可选。无签名配置时 debug 照常，release 报错说明缺什么。复制 `local.properties.example` 为 `local.properties`（已 gitignore）填 keystore 路径、密码文件路径、别名。
