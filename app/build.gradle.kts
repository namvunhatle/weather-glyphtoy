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
        versionCode = 11
        versionName = "0.3.0-beta"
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
