/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipe.dtos.models

data class RecipeFileDtoPreview(
  val id: String,
  /** Position within the images of the recipe, starting at 0 without gaps */
  val index: Int,
  val path: String,
)
