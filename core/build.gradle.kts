// Plain JVM module: the renderer and toy logic cannot import Android by construction.
plugins { id("org.jetbrains.kotlin.jvm") }

kotlin { jvmToolchain(17) }

dependencies { testImplementation("junit:junit:4.13.2") }

// The state sheet is drawn from local-art/ when it exists, so a change there must rerun the tests.
tasks.test { inputs.files(rootProject.fileTree("local-art")) }
