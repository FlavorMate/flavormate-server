/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.models

import de.flavormate.shared.enums.Course
import de.flavormate.shared.enums.Diet

data class SharedRecipe(
  val id: String,
  val label: String,
  val images: List<SharedImage>,
  val description: String?,
  val prepTime: String?,
  val cookTime: String?,
  val restTime: String?,
  val serving: SharedServing,
  val ingredientGroups: List<SharedIngredientGroup>,
  val instructionGroups: List<SharedInstructionGroup>,
  val diet: Diet,
  val dietLabel: String,
  val course: Course,
  val courseLabel: String,
  val categories: List<String>,
  val tags: List<String>,
  val author: String,
  val createdOn: String,
  val url: String?,
)
