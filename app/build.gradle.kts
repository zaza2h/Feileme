plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

abstract class BundleProjectDocs : DefaultTask() {
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val documents: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun bundle() {
        documents.forEach { it.copyTo(outputDir.file(it.name).get().asFile, overwrite = true) }
    }
}

androidComponents.onVariants { variant ->
    val root = rootProject.layout.projectDirectory
    val task = tasks.register<BundleProjectDocs>("bundle${variant.name.replaceFirstChar { it.uppercase() }}ProjectDocs") {
        documents.from(root.file("CHANGELOG.txt"), root.file("LICENSE"), root.file("NOTICE.txt"))
    }
    variant.sources.assets?.addGeneratedSourceDirectory(task, BundleProjectDocs::outputDir)
}

android {
    namespace = "com.hitgum.feileme"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.hitgum.feileme"
        minSdk = 31
        targetSdk = 36
        versionCode = 11
        versionName = "1.0.0 Beta 3"
        // Use -PgpuWaterOrb=false to compare against Canvas on supported devices.
        buildConfigField("boolean", "GPU_WATER_ORB",
            providers.gradleProperty("gpuWaterOrb").getOrElse("true").toBoolean().toString())

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".demo"
            matchingFallbacks += "debug"
        }
        release {
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation("com.materialkolor:material-color-utilities:4.1.1")
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.navigation.compose)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
