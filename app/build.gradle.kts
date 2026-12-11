import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.androidx.room)
}

// Release signing stays outside the repository: local.properties (git-ignored) may set
// tinybit.signing=<path to a properties file with storeFile, storePassword, keyAlias, keyPassword>.
// Without it, release builds fall back to the debug key.
val tinybitSigning = Properties().apply {
    val local = rootProject.file("local.properties")
    val path = if (local.isFile) Properties().apply { local.inputStream().use { load(it) } }.getProperty("tinybit.signing") else null
    val file = path?.let { File(it) }
    if (file != null && file.isFile) file.inputStream().use { load(it) }
}

android {
    namespace = "com.layfate.tinybit"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.layfate.tinybit"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (tinybitSigning.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(tinybitSigning.getProperty("storeFile"))
                storePassword = tinybitSigning.getProperty("storePassword")
                keyAlias = tinybitSigning.getProperty("keyAlias")
                keyPassword = tinybitSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 shrinking and optimisation: release builds run far smoother than debug builds.
            optimization {
                enable = true
            }
            proguardFiles("proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.all {
            // The pixel-engine tests write their previews here (see PixelEngineTest).
            it.systemProperty("tinybit.out", layout.buildDirectory.dir("pixel-out").get().asFile.absolutePath)
            it.systemProperty("tinybit.samples", providers.environmentVariable("TINYBIT_SAMPLES").getOrElse(file("src/test/resources/samples").absolutePath))
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.mlkit.subject.segmentation)
    implementation(libs.mlkit.image.labeling)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
