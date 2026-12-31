plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.ghhccghk.yadeahook"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.ghhccghk.yadeahook"
        minSdk = 28
        targetSdk = 37
        versionCode = 5
        versionName = "0.5.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.material3)
    implementation(libs.miuix.icons)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)


    val ezHookToolVersion = "1.1.3"

    implementation(libs.ezhooktool.core)
    implementation(libs.ezhooktool.hook.xposed.x102)
    implementation(libs.gson)
    implementation(libs.superlyricapi)
    implementation(libs.lyrics.ui)
    implementation(libs.lyrics.core)
    // lyrics-ui 1.0.19 is compiled against lyrics-core 0.4.5. Newer core releases
    // change KaraokeSyllable's generated copy$default ABI and crash KaraokeLineText.
    implementation("com.mocharealm.accompanist:lyrics-core:0.4.5") {
        version {
            strictly("0.4.5")
        }
    }
    implementation(libs.hiddenapibypass)
    implementation(libs.meowui.xposed)
    implementation(libs.xposed.service)

    // 如果你的模块直接使用 Xposed / libxposed 的类型，
    // 还需要额外声明对应运行时 API。
    compileOnly(libs.xpoesdapi)
}
