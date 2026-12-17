plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.kapt")
}

// 极播 TV 版（私有自用，不公开发布）。2026-12-16 用户定：
// TV 版是新版本、独立产品线，与手机版不同步代码/文案/版本；
// 共享文件里的 TV 改动须 isTv 门控并标注 TV 专属，不回同步手机版。架构：与手机版共用同一份
// 源码——:tv 通过 sourceSets 直接引用 ../app/src/main 的
// java/res/assets/jniLibs，同一份源文件编译进两个包，禁拷代码
// 分叉。namespace 与 app 相同（com.haodaer.cinema），故共享源码
// 的 R 引用零改动；applicationId 独立（.tv 后缀），两包可共存。
// TV 自有代码只放 tv/src/main/java（TvMainActivity），自有资源
// 只放 tv/src/main/res（leanback banner），manifest 自有。
//
// 签名照 app：local.properties 读 keystore（键名见
// local.properties.example），正式签名，密码不入工程文件。
val jiboLocalProps: Map<String, String> = rootProject.file("local.properties")
    .takeIf { it.exists() }
    ?.readLines()
    ?.mapNotNull { line ->
        val t = line.trim()
        if (t.isEmpty() || t.startsWith("#") || !t.contains('=')) null
        else t.substringBefore('=').trim() to t.substringAfter('=').trim()
    }
    ?.toMap()
    ?: emptyMap()
val jiboStoreFile = jiboLocalProps["jibo.storeFile"]?.takeIf { it.isNotBlank() }
val jiboPassFile = jiboLocalProps["jibo.storePasswordFile"]?.takeIf { it.isNotBlank() }
val jiboKeyAlias = jiboLocalProps["jibo.keyAlias"]?.takeIf { it.isNotBlank() } ?: "jibo-release"
val jiboSigningReady = jiboStoreFile != null && jiboPassFile != null

gradle.taskGraph.whenReady {
    if (!jiboSigningReady && allTasks.any { it.name.contains("Release") }) {
        throw GradleException(
            "正式签名未配置：在工程根目录 local.properties 里设置 " +
                "jibo.storeFile 与 jibo.storePasswordFile（键名见 local.properties.example）"
        )
    }
}

android {
    namespace = "com.haodaer.cinema"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.haodaer.cinema.tv"
        minSdk = 26
        targetSdk = 34
        versionCode = 9
        versionName = "0.1.8-tv"
        ndk { abiFilters += "arm64-v8a" }
    }
    signingConfigs {
        create("release") {
            if (jiboSigningReady) {
                storeFile = file(jiboStoreFile!!)
                val pass = file(jiboPassFile!!).readText().trim()
                storePassword = pass
                keyAlias = jiboKeyAlias
                keyPassword = pass
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
        debug { isMinifyEnabled = false }
    }
    // 共享源码：app 的 java/res/assets/jniLibs 原样进 TV 包。
    // manifest 不共享（TV 自有 leanback 声明，见
    // tv/src/main/AndroidManifest.xml）。
    sourceSets {
        getByName("main") {
            java.srcDirs("src/main/java", "../app/src/main/java")
            res.srcDirs("src/main/res", "../app/src/main/res")
            // TV 自有 assets 在前（原色海边主题 theme_*_tv），
            // app 的共享 assets 随后；同名不冲突、手机版不带 TV 图。
            // 2026-12-16 用户定：TV 版砍多主题只留原色青绿——
            // 手机版七套主题图、六色加载小极、TV 六套变体一律
            // 不进 TV 包（TV 六套素材文件已移出 assets 归档，
            // 这里再加排除作保险）。
            assets.srcDirs("src/main/assets", "../app/src/main/assets")
            jniLibs.srcDirs("../app/src/main/jniLibs")
        }
    }
    buildFeatures { compose = true }
    // 2026-12-16 用户定 TV 单主题：手机版七套主题图与六色
    // 加载小极不进 TV 包（aapt 按文件名模式忽略资产目录/文件）。
    androidResources {
        ignoreAssetsPattern =
            "theme_wallpapers:theme_avatars:" +
            "loading_chibi_tianlan.webp:loading_chibi_jinhuang.webp:" +
            "loading_chibi_zhenghong.webp:loading_chibi_fenhong.webp:" +
            "loading_chibi_yinbai.webp:loading_chibi_chunhei.webp:" +
            "xiaoji-tianlan.webp:xiaoji-jinhuang.webp:xiaoji-zhenghong.webp:" +
            "xiaoji-fenhong.webp:xiaoji-yinbai.webp:xiaoji-chunhei.webp"
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.4.6" }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

dependencies {
    // 与 app 完全相同的依赖集（共享源码需要什么，TV 就带什么）。
    implementation(project(":core"))
    testImplementation("junit:junit:4.13.2")
    val composeBom = platform("androidx.compose:compose-bom:2023.10.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.8.1")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("androidx.media3:media3-exoplayer:1.2.0")
    implementation("androidx.media3:media3-ui:1.2.0")
    implementation("androidx.media3:media3-common:1.2.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    implementation("io.coil-kt:coil-compose:2.5.0")
    implementation("io.coil-kt:coil-video:2.5.0")
    implementation("com.github.anilbeesetti.nextlib:nextlib-media3ext:v0.6.0")
    implementation("io.github.blankyn:ijkplayer-java:0.0.16")
    implementation("io.github.blankyn:ijkplayer-ex_so:0.0.16")
    implementation("com.hierynomus:smbj:0.13.0")
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    // TV 专属：手机联动二维码，手机版不带。
    implementation(files("libs/zxing-core-3.5.3.jar")) // ZXing core 3.5.3 Apache-2.0, vendored jar (online resolution unreliable)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
}
