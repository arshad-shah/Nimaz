package com.arshadshah.nimaz.buildlogic

import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test

/**
 * The Play Store screenshot renders (`scripts/store_screenshots/build.sh`).
 *
 * A module that owns a store screen keeps its render class in **`src/storeShots/kotlin`**, a
 * directory no source set knows about. Only when the build is run with **`-PstoreShots`** is it
 * added to the module's unit-test source set, together with the shared capture harness in
 * `scripts/store_screenshots/harness`. Without the property the files are not compiled, linted or
 * run — so the renders can never slow down or break `testDebugUnitTest`, `check` or CI, which is
 * the whole reason they do not live in `src/test`.
 *
 * The test JVM is forked and inherits nothing, so the output directory and the locale list are
 * forwarded as system properties (`-PstoreShotsOut`, `-PstoreShotsLocales`).
 */
internal fun Project.configureStoreShots() {
    if (!providers.gradleProperty("storeShots").isPresent) return
    val shots = layout.projectDirectory.dir("src/storeShots/kotlin")
    if (!shots.asFile.isDirectory) return
    val harness = rootProject.layout.projectDirectory.dir("scripts/store_screenshots/harness")

    extensions.configure(LibraryExtension::class.java) {
        sourceSets.getByName("test").kotlin.directories.apply {
            add(shots.asFile.path)
            add(harness.asFile.path)
        }
    }
    val out = providers.gradleProperty("storeShotsOut")
        .orElse(rootProject.layout.buildDirectory.dir("storeShots/raw").map { it.asFile.path })
    val locales = providers.gradleProperty("storeShotsLocales").orElse("en,de,fr,id,ms,tr")
    tasks.withType(Test::class.java).configureEach {
        systemProperty("nimaz.storeShots.out", out.get())
        systemProperty("nimaz.storeShots.locales", locales.get())
        outputs.upToDateWhen { false }
    }
}
