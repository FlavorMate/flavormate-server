/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.models

/** [amount] and the units are used by `recipe.js` to scale the recipe */
data class SharedIngredient(
  val amount: Double?,
  val amountLabel: String,
  val unitOne: String?,
  val unitOther: String?,
  val label: String,
)
