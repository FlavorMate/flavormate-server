/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.models.common

import com.fasterxml.jackson.annotation.JsonIgnore

/**
 * Nutrition values, null means unknown. They belong to 100 gram if they come from Open Food Facts,
 * i.e. if [openFoodFactsId] is set, otherwise to the whole amount of the ingredient.
 */
data class IENutrition(
  val openFoodFactsId: String?,
  val carbohydrates: Double?,
  val energyKcal: Double?,
  val fat: Double?,
  val saturatedFat: Double?,
  val sugars: Double?,
  val fiber: Double?,
  val proteins: Double?,
  val salt: Double?,
  val sodium: Double?,
) {
  @get:JsonIgnore
  val isEmpty
    get() = openFoodFactsId.isNullOrBlank() && !hasAnyNutritionalValue

  @get:JsonIgnore
  val hasAnyNutritionalValue
    get() =
      listOf(carbohydrates, energyKcal, fat, fiber, proteins, salt, saturatedFat, sodium, sugars)
        .any { it != null && it > 0 }

  fun plus(other: IENutrition?): IENutrition {
    if (other == null) return this

    return IENutrition(
      openFoodFactsId = null,
      carbohydrates = add(carbohydrates, other.carbohydrates),
      energyKcal = add(energyKcal, other.energyKcal),
      fat = add(fat, other.fat),
      saturatedFat = add(saturatedFat, other.saturatedFat),
      sugars = add(sugars, other.sugars),
      fiber = add(fiber, other.fiber),
      proteins = add(proteins, other.proteins),
      salt = add(salt, other.salt),
      sodium = add(sodium, other.sodium),
    )
  }

  fun multiply(factor: Double): IENutrition =
    copy(
      carbohydrates = carbohydrates?.times(factor),
      energyKcal = energyKcal?.times(factor),
      fat = fat?.times(factor),
      saturatedFat = saturatedFat?.times(factor),
      sugars = sugars?.times(factor),
      fiber = fiber?.times(factor),
      proteins = proteins?.times(factor),
      salt = salt?.times(factor),
      sodium = sodium?.times(factor),
    )

  /** Unknown plus unknown stays unknown instead of becoming zero */
  private fun add(
    a: Double?,
    b: Double?,
  ): Double? = if (a == null && b == null) null else (a ?: 0.0) + (b ?: 0.0)

  companion object {
    val empty
      get() = IENutrition(null, null, null, null, null, null, null, null, null, null)
  }
}
