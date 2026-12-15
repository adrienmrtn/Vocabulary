import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Values that differ between machines or must not be committed come from
// `android/local.properties`, Gradle properties (-P) or the environment.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun setting(name: String, default: String = ""): String =
    (project.findProperty(name) as String?)
        ?: localProperties.getProperty(name)
        ?: System.getenv(name)
        ?: default

/** The iOS app's folder: the catalogues, texts, fonts and pictures are read from there at build time. */
val iosFolder = rootProject.projectDir.parentFile.resolve("Bovary")

android {
    namespace = "com.vikstudios.bovary"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.vikstudios.bovary"
        minSdk = 26
        targetSdk = 36
        versionCode = setting("BOVARY_VERSION_CODE", "1").toInt()
        versionName = "1.0"

        // Public values, meant to ship in the app.
        buildConfigField("String", "REVENUECAT_KEY", "\"${setting("REVENUECAT_ANDROID_KEY", "goog_fWGYUIBstRyMnTeMorKpRfgpdGE")}\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"${setting("GOOGLE_WEB_CLIENT_ID")}\"")
        // Meta (MetaAds.kt): the app's identifiers, from developers.facebook.com (App settings > Basic,
        // and > Advanced for the client token). Public values; left empty, the SDK stays off.
        resValue("string", "facebook_app_id", setting("META_APP_ID"))
        resValue("string", "facebook_client_token", setting("META_CLIENT_TOKEN"))
    }

    signingConfigs {
        create("release") {
            val store = setting("ANDROID_KEYSTORE_FILE")
            if (store.isNotEmpty()) {
                storeFile = file(store)
                storePassword = setting("ANDROID_KEYSTORE_PASSWORD")
                keyAlias = setting("ANDROID_KEY_ALIAS")
                keyPassword = setting("ANDROID_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (setting("ANDROID_KEYSTORE_FILE").isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // The Meta identifiers are string resources (resValue above).
        resValues = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

/**
 * Copies the iOS app's catalogues and interface texts into the Android assets.
 * Nothing is copied by hand: the files in `Bovary/` stay the only source.
 */
abstract class CopyBovaryAssets : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val out = outputDir.get().asFile
        out.deleteRecursively()
        out.mkdirs()
        val files = source.get().asFile.listFiles().orEmpty().filter {
            it.name.endsWith(".json") &&
                (it.name.startsWith("words") || it.name.startsWith("strings_") || it.name.startsWith("expressions_") ||
                    it.name == "featured.json")
        }
        check(files.any { it.name == "words.json" }) { "Bovary/words.json is missing" }
        files.forEach { it.copyTo(out.resolve(it.name), overwrite = true) }
    }
}

/**
 * Turns the iOS asset catalogue and fonts into Android resources: every
 * picture of `Assets.xcassets` as a drawable of the same name, the 1.0.2
 * fonts, and the adaptive launcher icon (the iOS app icon). Android keeps a single icon: switching launcher icons means
 * disabling activity aliases, which restarts the app and removes the member's
 * shortcuts on many launchers.
 */
abstract class CopyBovaryResources : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val root = source.get().asFile
        val out = outputDir.get().asFile
        out.deleteRecursively()

        // The 1.0.2 fonts: Roboto Slab for titles and words, Roboto for the
        // interface, Caveat Brush for the handwritten notes.
        val font = out.resolve("font").apply { mkdirs() }
        mapOf(
            "RobotoSlab-Medium" to "roboto_slab_medium", "RobotoSlab-Bold" to "roboto_slab_bold",
            "RobotoSlab-ExtraBold" to "roboto_slab_extrabold", "Roboto-Regular" to "roboto_regular",
            "Roboto-Medium" to "roboto_medium", "Roboto-Bold" to "roboto_bold",
            "CaveatBrush-Regular" to "caveat_brush",
        ).forEach { (file, name) -> root.resolve("Fonts/$file.ttf").copyTo(font.resolve("$name.ttf")) }

        val drawable = out.resolve("drawable-nodpi").apply { mkdirs() }
        root.resolve("Assets.xcassets").listFiles().orEmpty()
            .filter { it.name.endsWith(".imageset") }
            .forEach { set ->
                val name = set.name.removeSuffix(".imageset")
                val picture = set.listFiles().orEmpty().firstOrNull {
                    it.extension.lowercase() in setOf("png", "jpg", "jpeg")
                } ?: return@forEach
                val extension = if (picture.extension.lowercase() == "png") "png" else "jpg"
                picture.copyTo(drawable.resolve("$name.$extension"))
            }

        // The launcher icon: the iOS app icon (Bovary, the ink drop, on mint), whole
        // within the part of the adaptive icon a launcher always shows.
        root.resolve("Assets.xcassets/AppIcon.appiconset/AppIcon.png").copyTo(drawable.resolve("app_icon.png"))
        out.resolve("values").apply { mkdirs() }.resolve("icon_colors.xml").writeText(
            "<resources>\n    <color name=\"icon_background\">#E3FAF7</color>\n</resources>\n"
        )
        out.resolve("drawable").apply { mkdirs() }.resolve("icon_foreground.xml").writeText(
            """
            <inset xmlns:android="http://schemas.android.com/apk/res/android"
                android:drawable="@drawable/app_icon"
                android:inset="16.7%" />
            """.trimIndent() + "\n"
        )
        out.resolve("mipmap-anydpi-v26").apply { mkdirs() }.resolve("ic_launcher.xml").writeText(
            """
            <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                <background android:drawable="@color/icon_background" />
                <foreground android:drawable="@drawable/icon_foreground" />
            </adaptive-icon>
            """.trimIndent() + "\n"
        )
    }
}

val copyBovaryAssets = tasks.register<CopyBovaryAssets>("copyBovaryAssets") {
    source.set(iosFolder)
    outputDir.set(layout.buildDirectory.dir("generated/bovary/assets"))
}

val copyBovaryResources = tasks.register<CopyBovaryResources>("copyBovaryResources") {
    source.set(iosFolder)
    outputDir.set(layout.buildDirectory.dir("generated/bovary/res"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyBovaryAssets, CopyBovaryAssets::outputDir)
        variant.sources.res?.addGeneratedSourceDirectory(copyBovaryResources, CopyBovaryResources::outputDir)
    }
}

dependencies {
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.process)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.ktor.okhttp)

    implementation(libs.revenuecat)
    implementation(libs.credentials)
    implementation(libs.credentials.play)
    implementation(libs.googleid)
    implementation(libs.play.review)
    implementation(libs.facebook.core)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
