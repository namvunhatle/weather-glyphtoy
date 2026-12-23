import groovy.json.JsonSlurper
import java.util.Locale
import javax.inject.Inject

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.weatherglyph.toy"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.weatherglyph.toy"
        minSdk = 33 // the Glyph Matrix SDK requires 33
        targetSdk = 36
        versionCode = 15
        versionName = "0.7.0-beta"
    }
    buildTypes {
        release {
            // R8 in full mode with optimized resource shrinking, both on by default in this Android plugin.
            // No keep rules of our own: the manifest's classes are kept by the rules the plugin makes, the
            // libraries bring theirs, and the Glyph SDK uses no reflection (it talks to Nothing's service by
            // fixed strings and transaction numbers, which R8 does not change).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Both supported phones are 64-bit ARM.
            ndk { abiFilters += "arm64-v8a" }
        }
    }
    // The app is in English only; the libraries would add their few words in dozens of other languages.
    androidResources { localeFilters += "en" }
    // An encrypted list of the dependencies for Google Play, where this app is not.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    testOptions {
        unitTests {
            // Robolectric draws the screens with the app's own strings and fonts.
            isIncludeAndroidResources = true
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Files that only development tools read: the coroutine debugger, the layout inspector and Kotlin reflection,
// which the app does not include.
androidComponents.onVariants(androidComponents.selector().withBuildType("release")) {
    it.packaging.resources.excludes.addAll("DebugProbesKt.bin", "kotlin/**", "META-INF/*.version")
}

// Screenshots go to build/screens at the root of the project.
tasks.withType<Test>().configureEach {
    val screens = rootProject.layout.buildDirectory.dir("screens")
    systemProperty("screens.dir", screens.get().asFile.absolutePath)
    systemProperty("roborazzi.test.record", "true")
    if (name == "testDebugUnitTest") outputs.dir(screens)
}

val glyphSdk = file("libs/glyph-matrix-sdk-2.0.aar")

val checkGlyphSdk = tasks.register("checkGlyphSdk") {
    val sdk = glyphSdk
    doLast { check(sdk.exists()) { "Missing $sdk. Run scripts/fetch-glyph-sdk.sh first." } }
}
tasks.named("preBuild") { dependsOn(checkGlyphSdk) }

// Nothing Weather's pictures are Nothing's copyright: bundled from the gitignored local-art/ when it is
// there, and simply absent otherwise.
abstract class BundleArt : DefaultTask() {
    @get:InputFiles
    abstract val pictures: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val assets: DirectoryProperty

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun bundle() {
        files.sync {
            from(pictures)
            into(assets.dir("art"))
        }
    }
}

val bundleArt = tasks.register<BundleArt>("bundleArt") {
    pictures.from(rootProject.fileTree("local-art") { include("*.gwf") })
}
androidComponents.onVariants { it.sources.assets?.addGeneratedSourceDirectory(bundleArt, BundleArt::assets) }

// The app icon is a weather picture in dots: for a personal build the last frame of Nothing's picture from
// local-art/, otherwise our own drawing in icon-own.json.
abstract class LauncherIcon : DefaultTask() {
    @get:InputFile
    abstract val own: RegularFileProperty

    @get:InputFiles
    abstract val picture: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val res: DirectoryProperty

    @TaskAction
    fun draw() {
        val dots = picture.files.firstOrNull()?.let { lastFrame(it.readBytes()) }?.takeIf { it.isNotEmpty() }
            ?: (JsonSlurper().parse(own.get().asFile) as List<*>).flatMapIndexed { y, row ->
                row.toString().mapIndexedNotNull { x, c -> (x to y).takeIf { c == '#' } }
            }
        val left = dots.minOf { it.first }
        val right = dots.maxOf { it.first }
        val top = dots.minOf { it.second }
        val bottom = dots.maxOf { it.second }
        // Of the 108 of an adaptive icon 72 are seen; the longer side of the picture takes 62% of that.
        val cell = 0.62 * 72 / maxOf(right - left + 1, bottom - top + 1)
        val r = 0.42 * cell
        fun n(value: Double) = String.format(Locale.ROOT, "%.3f", value)
        val circles = dots.joinToString("") { (x, y) ->
            val cx = 54 + (x - (left + right) / 2.0) * cell
            val cy = 54 + (y - (top + bottom) / 2.0) * cell
            "M${n(cx - r)},${n(cy)}a${n(r)},${n(r)} 0 1,0 ${n(2 * r)},0a${n(r)},${n(r)} 0 1,0 ${n(-2 * r)},0z"
        }
        res.get().file("drawable/ic_launcher_foreground.xml").asFile.apply { parentFile.mkdirs() }.writeText(
            """
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="108dp" android:height="108dp"
                android:viewportWidth="108" android:viewportHeight="108">
                <path android:fillColor="#FFFFFF" android:pathData="$circles" />
            </vector>
            """.trimIndent(),
        )
    }

    /** The lit dots of the last frame of a .gwf picture, or null for a file that is not a whole one. */
    private fun lastFrame(bytes: ByteArray): List<Pair<Int, Int>>? {
        if (bytes.size < 10 || String(bytes, 0, 4) != "GWF2") return null
        fun u8(i: Int) = bytes[i].toInt() and 0xFF
        val width = u8(4)
        val size = width * u8(5)
        val count = u8(6) * 256 + u8(7)
        if (size == 0 || count == 0 || bytes.size.toLong() != 10 + size.toLong() * count) return null
        return (0 until size).filter { u8(bytes.size - size + it) > 0 }.map { it % width to it / width }
    }
}

val launcherIcon = tasks.register<LauncherIcon>("launcherIcon") {
    own.set(layout.projectDirectory.file("icon-own.json"))
    picture.from(rootProject.fileTree("local-art") { include("partlycloudy.gwf") })
}
androidComponents.onVariants { it.sources.res?.addGeneratedSourceDirectory(launcherIcon, LauncherIcon::res) }

dependencies {
    implementation(project(":core"))
    implementation(files(glyphSdk))
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    testImplementation("junit:junit:4.13.2")
    // Renders the screens to PNG on the JVM.
    testImplementation(platform("androidx.compose:compose-bom:2026.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.82.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.82.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // Android has org.json built in, but the android.jar used by JVM tests only has stubs of it.
    testImplementation("org.json:json:20261213")
}
