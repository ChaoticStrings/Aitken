plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Shared test fixtures live at the repository root, next to app/, because the Prototype suites
// and tools/replay read the same files.
val fixturesDir: File = rootProject.layout.projectDirectory.dir("fixtures").asFile
// -PupdateDetectorGolden=true rewrites fixtures/session_trimmed_90s/expected/detector.json.
val updateDetectorGolden: String = providers.gradleProperty("updateDetectorGolden").getOrElse("false")

android {
    namespace = "com.chaotic.aitken"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.chaotic.aitken"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }

    // DetectorParityTest replays the shared real-ride fixture and compares with its golden file
    // (cleanup slice S1). Declaring the folder as an input makes Gradle rerun the test when the
    // fixture or the golden file changes, instead of reporting it up to date.
    testOptions {
        unitTests.all { test ->
            test.systemProperty("aitken.fixturesDir", fixturesDir.absolutePath)
            test.systemProperty("aitken.updateDetectorGolden", updateDetectorGolden)
            test.inputs.dir(fixturesDir).withPropertyName("sharedFixtures")
        }
    }
}

dependencies {
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.play.services.location)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    // Field map. The OpenGL build, not the default Vulkan one, which marks Vulkan 1.0 as a
    // required feature (docs/development/DECISIONS.md, "Field map").
    implementation(libs.maplibre.android.opengl)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
