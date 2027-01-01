import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing comes from environment variables (set by CI from repository secrets).
// Without them the release build falls back to the debug key so it still installs.
// `-Pdemo` builds app.folio.shelf.demo with sample progress, for screenshots, next to the real install.
val demo = project.hasProperty("demo")

val releaseKeystore = System.getenv("SIGNING_KEYSTORE_PATH")?.let(::file)?.takeIf { it.exists() }

android {
    namespace = "app.folio"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.folio.shelf"
        minSdk = 28
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = System.getenv("VERSION_NAME") ?: "1.0.0"
        buildConfigField("boolean", "DEMO", demo.toString())
        buildConfigField("String", "DEMO_LANG", "\"${(project.findProperty("demolang") as String?).orEmpty()}\"")
        if (demo) applicationIdSuffix = ".demo"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Keeps a debug install from ever replacing (or wiping) the real app on the same phone.
            if (!demo) applicationIdSuffix = ".dev"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        generateLocaleConfig = true
        noCompress += listOf("png", "webp", "json", "gif")
    }
    bundle {
        language {
            enableSplit = false
        }
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    lint {
        error += "MissingTranslation"
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        disable += "ObsoleteSdkInt"
        warningsAsErrors = false
        abortOnError = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.exifinterface)
    implementation(libs.osmdroid)
    implementation(libs.androidx.profileinstaller)
    implementation("androidx.biometric:biometric:1.1.0")
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(libs.robolectric)
}

// `-Prender` draws screens to app/build/art. It is not a test.
tasks.withType<Test>().configureEach {
    if (!project.hasProperty("render")) exclude("**/Render*")
    maxHeapSize = "2g"
    systemProperty("render.out", layout.buildDirectory.dir("art").get().asFile.absolutePath)
    (project.findProperty("lang") as String?)?.let { systemProperty("render.lang", it) }
}
