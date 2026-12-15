plugins {
    id("nimaz.android.feature")
    // Merged into :app:jacocoTestReport via `coverageModules`. A module that leaves :app without
    // this makes the reported coverage rise by measuring less.
    jacoco
}

android {
    namespace = "com.arshadshah.nimaz.feature.stats"

    testOptions {
        unitTests {
            // Parity with `:app`, `:core:ui` and the other feature modules: a ViewModel that
            // reports through the static `CrashReporter`/`AppAnalytics` needs default values, and
            // the Robolectric screen tests need the merged resources.
            isReturnDefaultValues = true
            isIncludeAndroidResources = true
        }
    }
}

/**
 * Locked from the start. See `COVERAGE_EXCLUSIONS` and `coverageFloor` in `build-logic` for what
 * is measured and how the ratchet works.
 *
 * The branch floor sits below the line floor for the reason every Compose module's does: the
 * Compose compiler emits an unreachable `$dirty` branch per parameter of every restartable
 * composable, and the default-argument lines (`viewModel = hiltViewModel()`,
 * `modifier = Modifier`) run only when a caller omits them, which no test does.
 */
nimazCoverage {
    lineFloor.set(0.80)
    branchFloor.set(0.60)
}

// The central Statistics page — `screens/stats` and `viewmodel/stats`.
//
// **Its own module because it reads six product areas.** Inside `:feature:tracker` it would make
// the prayer tracker the owner of Qur'an, Qaida and zakat figures. Like `:feature:onboarding` it
// needs nothing from `:app`: it reads `StatisticsUseCases` from `:core:domain`, and every figure
// is assembled below it, so this module only draws them.
dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:common"))
    implementation(project(":core:ui"))
    implementation(project(":core:navigation"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.hilt.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.google.truth)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(testFixtures(project(":core:common")))

    // The screen and the graph are exercised under Robolectric, with the SDK and a plain
    // Application pinned in `src/testDebug/resources/robolectric.properties` — a properties file
    // is a resource of its source set and does not travel with the tests that need it.
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(testFixtures(project(":core:ui")))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
