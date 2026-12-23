/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import java.nio.file.Path
import kotlin.io.path.exists

/** A file of the project. Quarkus runs the tests in a folder below `build`. */
fun projectFile(path: String): Path =
  generateSequence(Path.of("").toAbsolutePath()) { it.parent }
    .first { it.resolve("settings.gradle.kts").exists() }
    .resolve(path)
