/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.models

/** Part of an instruction. Those with an [amount] are scaled by `recipe.js`. */
data class SharedInstructionPart(
  val text: String,
  val amount: Double? = null,
)
