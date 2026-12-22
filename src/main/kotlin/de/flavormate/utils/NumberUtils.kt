/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import de.flavormate.shared.enums.Language
import de.flavormate.utils.NumberUtils.isInteger
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.*
import java.util.regex.Pattern
import kotlin.math.floor

object NumberUtils {
  fun beautify(value: Double): String? =
    when {
      isInteger(value) -> value.toInt().toString()
      value < 0 -> null
      else -> DecimalFormat("0.00").format(value)
    }

  fun tryParseDouble(
    value: String,
    defaultVal: Double,
  ): Double = runCatching { value.toDouble() }.getOrDefault(defaultVal)

  fun isInteger(value: Double): Boolean =
    (value == floor(value)) && !java.lang.Double.isInfinite(value)

  /** Accepts a comma as decimal separator, except for English thousands such as `1,000`. */
  fun parseAmount(
    input: String,
    language: Language?,
  ): Double? {
    val isThousands = language == Language.EN && input.matches("[1-9]\\d{0,2},\\d{3}".toRegex())

    return input.replace(",", if (isThousands) "" else ".").toDoubleOrNull()
  }

  fun convertExtendedFractionString(input: String): String {
    // Define a regular expression pattern to match fractions like "¼", "½", "⅓", "⅔", etc.
    val pattern =
      Pattern.compile("(\\d+)\\s*¼|¼|(\\d+)\\s*½|½|(\\d+)\\s*¾|¾|(\\d+)\\s*⅓|⅓|(\\d+)\\s*⅔|⅔")

    // Create a Matcher object to find matches in the input string.
    val matcher = pattern.matcher(input)

    // Iterate through the matches and replace them with the decimal equivalents.
    val result = StringBuilder()
    while (matcher.find()) {
      val match = matcher.group() // Get the matched text
      val decimalValue =
        when (match) {
          "¼" -> 0.25
          "½" -> 0.5
          "¾" -> 0.75
          "⅓" -> 1.0 / 3.0
          "⅔" -> 2.0 / 3.0
          else -> parseFraction(match)
        }

      // Not in scientific notation, which would be read as several numbers
      matcher.appendReplacement(result, decimalValue.toBigDecimal().toPlainString())
    }
    matcher.appendTail(result)

    return result.toString()
  }

  // Custom fraction parser
  private fun parseFraction(fraction: String): Double {
    val cleanedFraction = fraction.replace("\\s".toRegex(), "")
    val numerator = cleanedFraction.substring(0, cleanedFraction.length - 1).toDouble()
    val fractionChar = cleanedFraction[cleanedFraction.length - 1]

    return when (fractionChar) {
      '¼' -> numerator + 0.25
      '½' -> numerator + 0.5
      '¾' -> numerator + 0.75
      '⅓' -> numerator + 1.0 / 3.0
      '⅔' -> numerator + 2.0 / 3.0
      else -> throw IllegalArgumentException("Invalid fraction: $fraction")
    }
  }
}

operator fun Double?.plus(other: Double?): Double = (this ?: 0.0) + (other ?: 0.0)

val Double.beautify
  get(): String? =
    when {
      isInteger(this) -> this.toInt().toString()
      this < 0 -> null
      else -> DecimalFormat("0.00", DecimalFormatSymbols(Locale.ENGLISH)).format(this)
    }
