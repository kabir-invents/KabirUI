plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.kabirinvents.kabirlauncher"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.kabirinvents.kabirlauncher"
        minSdk = 24
        targetSdk = 37
        versionCode = 28
        versionName = "6.5.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Resolve signing from Gradle props, env, or the real user ~/.gradle/gradle.properties.
    // (Cursor/sandbox builds often redirect GRADLE_USER_HOME away from that file.)
    val userGradleProps: Map<String, String> by lazy {
        val file = file("${System.getProperty("user.home")}/.gradle/gradle.properties")
        if (!file.isFile) emptyMap()
        else file.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
            .associate { line ->
                val i = line.indexOf('=')
                line.substring(0, i).trim() to line.substring(i + 1).trim()
            }
    }
    fun kabirSigningProp(name: String): String? =
        (findProperty(name) as? String)?.takeIf { it.isNotBlank() }
            ?: System.getenv(name)?.takeIf { it.isNotBlank() }
            ?: userGradleProps[name]?.takeIf { it.isNotBlank() }
    val releaseStorePath = kabirSigningProp("KABIR_RELEASE_STORE")
    val releaseStoreFile = releaseStorePath?.let(::file)?.takeIf { it.isFile }
    if (releaseStoreFile != null) {
        signingConfigs.create("privateRelease") {
            storeFile = releaseStoreFile
            storePassword = kabirSigningProp("KABIR_RELEASE_STORE_PASSWORD")
            keyAlias = kabirSigningProp("KABIR_RELEASE_ALIAS")
            keyPassword = kabirSigningProp("KABIR_RELEASE_KEY_PASSWORD")
        }
    }
    buildTypes {
        // Opt-in QA build can coexist with the installed Play launcher.
        if (providers.gradleProperty("kabirPreview").orNull == "true") {
            getByName("debug") {
                applicationIdSuffix = ".preview"
                versionNameSuffix = "-preview"
            }
        }
        release {
            // Supply private release credentials through user Gradle properties or environment.
            signingConfig = signingConfigs.findByName("privateRelease")
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    lint {
        // Partial language packs intentionally fall back to the default resources.
        warning += "MissingTranslation"
    }
    bundle {
        language {
            // The in-app picker must work offline for languages other than the device language.
            enableSplit = false
        }
    }
    buildFeatures {
        compose = true
    }
    if (providers.gradleProperty("kabirPreview").orNull == "true") {
        sourceSets.getByName("debug").res.directories.add("src/preview/res")
    }
    sourceSets.getByName("main").assets.directories.apply {
        clear()
        add("src/main/assets-app")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
