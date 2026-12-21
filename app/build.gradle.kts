import java.security.KeyStore
import java.security.MessageDigest
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

val signingKey = rootProject.file(".local/uroboe.keystore")
val signingPropertiesFile = rootProject.file(".local/signing.properties")
val ciUnitTests = System.getenv("CI") == "true" &&
    gradle.startParameter.taskNames.isNotEmpty() &&
    gradle.startParameter.taskNames.all { it in setOf("testDebugUnitTest", ":app:testDebugUnitTest") }
val hasSigningKey = signingKey.isFile && signingPropertiesFile.isFile
if (!hasSigningKey && !ciUnitTests) {
    throw GradleException("Restore the uroboe signing key from 1Password before building.")
}
val signingProperties = Properties()
if (hasSigningKey) {
    signingPropertiesFile.inputStream().use { signingProperties.load(it) }
    val signingCertificate = KeyStore.getInstance("PKCS12").run {
        signingKey.inputStream().use { load(it, signingProperties.getProperty("storePassword").toCharArray()) }
        getCertificate(signingProperties.getProperty("keyAlias"))
            ?: throw GradleException("uroboe signing key alias not found.")
    }
    val signingFingerprint = MessageDigest.getInstance("SHA-256")
        .digest(signingCertificate.encoded).joinToString("") { "%02x".format(it) }
    if (signingFingerprint != "66a8c2cd34be5667c97668a7455c70856ed573f2adb18cc286832e27a4318709") {
        throw GradleException("Unexpected uroboe signing certificate.")
    }
}

android {
    namespace = "app.uroboe"
    compileSdk = 36
    buildToolsVersion = "35.0.0"

    defaultConfig {
        applicationId = "app.uroboe"
        minSdk = 26
        targetSdk = 36
        versionCode = 48
        versionName = "0.22.0"
    }

    signingConfigs {
        if (hasSigningKey) {
            create("stable") {
                storeFile = signingKey
                storePassword = signingProperties.getProperty("storePassword")
                keyAlias = signingProperties.getProperty("keyAlias")
                keyPassword = signingProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfigs.findByName("stable")?.let { signingConfig = it }
        }
        release {
            // v0.7.2（S-8）：R8 は意図的に無効。端末内完結・外部通信なし・秘密情報なしの小規模アプリで、
            // 難読化の利益より「検証したバイナリそのままを配る」確実さを優先する（APK は約2〜3MBで実害なし）。
            isMinifyEnabled = false
            signingConfigs.findByName("stable")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    // 実機なし検証の標準（2026-11-23）：Robolectric＋Roborazzi で主要画面を JVM 上で検証する
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "1024m"
                if (System.getenv("CI") == "true") {
                    it.exclude("**/ScreenshotTest.class")
                }
                // Robolectric のネイティブライブラリ展開先をプロジェクト内に寄せる
                // （この VM の /tmp は 512MB の tmpfs で、他プロジェクトの展開残りで埋まると展開に失敗する）
                val tmpDir = rootDir.resolve(".local/tmp").apply { mkdirs() }
                it.systemProperty("java.io.tmpdir", tmpDir.absolutePath)
                // この VM では Java の直通ネットワークが使えないため、Robolectric の
                // ランタイム取得もローカル mirror 経由にする（mirror は build.sh が設定した時だけ有効）
                val mirror = System.getenv("UROBOE_MIRROR")
                if (mirror != null) {
                    it.systemProperty("robolectric.dependency.repo.url", "$mirror/central")
                    it.systemProperty("robolectric.dependency.repo.id", "mirror")
                    it.systemProperty("java.net.preferIPv4Stack", "true")
                }
            }
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    // v0.8.0：PredictiveBackHandler（予測型バックの進捗取得）を使うため 1.10.1 へ上げる
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    // 実機なし検証の標準（2026-11-23）
    testImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.79.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.79.0")
}
