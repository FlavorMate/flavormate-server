/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.enums

import com.fasterxml.jackson.annotation.JsonValue

enum class Language(
  @JsonValue val value: String,
) {
  DE("de"),
  EN("en");

  companion object {
    /** Accepts languages with and without a region, such as `de`, `de-DE` and `de_DE` */
    fun from(value: String): Language? {
      val language = value.trim().split('-', '_').first()

      return entries.find { it.value.equals(language, ignoreCase = true) }
    }
  }
}
