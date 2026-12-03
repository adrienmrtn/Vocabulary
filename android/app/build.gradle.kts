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
                (it.name.startsWith("words") || it.name.startsWith("strings_") || it.name == "featured.json")
        }
        check(files.any { it.name == "words.json" }) { "Bovary/words.json is missing" }
        files.forEach { it.copyTo(out.resolve(it.name), overwrite = true) }
    }
}

/**
 * Turns the iOS asset catalogue and fonts into Android resources: every
 * picture of `Assets.xcassets` as a drawable of the same name, the two
 * Alegreya fonts, and one adaptive launcher icon per character and
 * background pair (the same 56 pairs as the iOS alternate icons, plus the
 * default one).
 */
abstract class CopyBovaryResources : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: DirectoryProperty

    /** The widget's name and description per language, from the iOS widget. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val widgetTexts: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val root = source.get().asFile
        val out = outputDir.get().asFile
        out.deleteRecursively()

        val font = out.resolve("font").apply { mkdirs() }
        root.resolve("Fonts/Alegreya-Bold.ttf").copyTo(font.resolve("alegreya_bold.ttf"))
        root.resolve("Fonts/Alegreya-Medium.ttf").copyTo(font.resolve("alegreya_medium.ttf"))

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

        // The widget's name and description, shown in the launcher's widget list
        // in the device's language.
        @Suppress("UNCHECKED_CAST")
        val texts = groovy.json.JsonSlurper().parse(widgetTexts.get().asFile) as Map<String, Map<String, String>>
        fun escape(text: String) = text.replace("&", "&amp;").replace("<", "&lt;")
            .replace("'", "\\'").replace("\"", "\\\"")
        texts.forEach { (code, values) ->
            val qualifiers = when (code) {
                "en" -> listOf("values")
                "pt-BR" -> listOf("values-pt-rBR", "values-pt")
                "pt-PT" -> listOf("values-pt-rPT")
                "he" -> listOf("values-iw")
                else -> listOf("values-$code")
            }
            qualifiers.forEach { folder ->
                out.resolve(folder).apply { mkdirs() }.resolve("widget_strings.xml").writeText(
                    "<resources>\n" +
                        "    <string name=\"widget_name\">${escape(values["name"].orEmpty())}</string>\n" +
                        "    <string name=\"widget_description\">${escape(values["summary"].orEmpty())}</string>\n" +
                        "</resources>\n"
                )
            }
        }

        // Keep in step with IconOptions in the app (and in Models.swift).
        val characters = listOf("char_emma", "char_flaubert", "char_sand", "char_austen", "char_woolf",
            "char_shelley", "char_dickinson")
        val backgrounds = listOf("0A5CFF", "FFF8F4", "F54B40", "FAB128", "E4F06A", "762C89", "1F8A8C", "F9A8D4")
        val icons = out.resolve("mipmap-anydpi-v26").apply { mkdirs() }
        val vectors = out.resolve("drawable").apply { mkdirs() }
        val colors = StringBuilder("<resources>\n")
        backgrounds.forEachIndexed { index, hex ->
            colors.append("    <color name=\"icon_background_$index\">#$hex</color>\n")
        }
        colors.append("</resources>\n")
        out.resolve("values").apply { mkdirs() }.resolve("icon_colors.xml").writeText(colors.toString())
        characters.forEachIndexed { index, image ->
            // The character fills the visible part of the adaptive icon, as it fills the iOS tile.
            vectors.resolve("icon_foreground_$index.xml").writeText(
                """
                <inset xmlns:android="http://schemas.android.com/apk/res/android"
                    android:drawable="@drawable/$image"
                    android:inset="18dp" />
                """.trimIndent() + "\n"
            )
        }
        characters.indices.forEach { character ->
            backgrounds.indices.forEach { background ->
                icons.resolve("ic_launcher_${character}_$background.xml").writeText(
                    """
                    <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                        <background android:drawable="@color/icon_background_$background" />
                        <foreground android:drawable="@drawable/icon_foreground_$character" />
                        <monochrome android:drawable="@drawable/icon_foreground_$character" />
                    </adaptive-icon>
                    """.trimIndent() + "\n"
                )
            }
        }
    }
}

val copyBovaryAssets = tasks.register<CopyBovaryAssets>("copyBovaryAssets") {
    source.set(iosFolder)
    outputDir.set(layout.buildDirectory.dir("generated/bovary/assets"))
}

val copyBovaryResources = tasks.register<CopyBovaryResources>("copyBovaryResources") {
    source.set(iosFolder)
    widgetTexts.set(rootProject.projectDir.parentFile.resolve("BovaryWidget/texts.json"))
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
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.credentials)
    implementation(libs.credentials.play)
    implementation(libs.googleid)
    implementation(libs.play.review)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
