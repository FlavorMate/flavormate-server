/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.models

data class SharedIngredientGroup(
  val label: String?,
  val ingredients: List<SharedIngredient>,
)
