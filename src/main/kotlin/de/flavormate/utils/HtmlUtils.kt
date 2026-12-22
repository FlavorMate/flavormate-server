/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.configuration.jackson.CustomObjectMapper

object HtmlUtils {
  /**
   * Converts a value to JSON that can be placed unescaped inside a `<script>` element.
   *
   * The text of a recipe could otherwise close the element with `</script>` and add its own code.
   * In JSON `<` only occurs within strings, where `\u003c` has the same meaning.
   */
  fun toScriptJson(value: Any): String =
    CustomObjectMapper.instance.writeValueAsString(value).replace("<", "\\u003c")
}
