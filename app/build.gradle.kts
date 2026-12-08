import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing keys live in keystore.properties (created by ./setup.sh, never committed)
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val buildingRelease = gradle.startParameter.taskNames.any { it.contains("Release", ignoreCase = true) }
if (buildingRelease && keystoreProps.isEmpty) {
    throw GradleException("keystore.properties not found. Run ./setup.sh once to create the release key.")
}

// Custom fonts: copies everything in <project>/fonts into the app's assets/fonts
abstract class CopyFontsTask : DefaultTask() {
    @get:InputFiles
    abstract val fontFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun copy() {
        val root = outputDir.get().asFile
        root.deleteRecursively()
        val target = File(root, "fonts").apply { mkdirs() }
        fontFiles.files.forEach { it.copyTo(File(target, it.name), overwrite = true) }
    }
}

val copyFonts = tasks.register<CopyFontsTask>("copyFonts") {
    fontFiles.from(rootProject.fileTree("fonts") {
        include("**/*.ttf", "**/*.otf", "**/*.TTF", "**/*.OTF")
    })
}

android {
    namespace = "com.souvik.sudarshan"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.souvik.sudarshan"
        minSdk = 23          // Android 6.0 Marshmallow
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
    }

    signingConfigs {
        create("release") {
            if (!keystoreProps.isEmpty) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
            // v1 (JAR) signing is required for Android 6; v2 for newer phones
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

// Registers the copied fonts as generated assets, so every task that reads assets waits for copyFonts
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(copyFonts, CopyFontsTask::outputDir)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}