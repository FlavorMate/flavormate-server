/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.mappers

import de.flavormate.extensions.importExport.models.ieRecipeDraft.IERecipeDraftServing
import de.flavormate.shared.enums.Language
import de.flavormate.utils.NumberUtils

object LDJsonServingMapper {
  private const val NUMBER = "\\d+(?:[.,]\\d+)?"

  /** The first number, the upper end of a range such as `4-6`, and everything after it */
  private val PATTERN = "($NUMBER)(?:\\s*(?:-|–|to|bis)\\s*$NUMBER)?(.*)".toRegex()

  /**
   * Splits a yield into amount and label. Texts before the number are dropped, as in `Serves 4`,
   * and a range is reduced to its lower end.
   */
  fun mapServing(
    input: String?,
    language: Language,
  ): IERecipeDraftServing {
    val match = input?.let { PATTERN.find(NumberUtils.convertExtendedFractionString(it)) }

    val (number, label) = match?.destructured ?: return IERecipeDraftServing.empty()

    val amount = NumberUtils.parseAmount(number, language)

    if (amount == null || amount <= 0) return IERecipeDraftServing.empty()

    return IERecipeDraftServing(amount = amount, label = label.trim())
  }
}
