/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share.models

data class SharedInstructionGroup(
  val label: String?,
  val instructions: List<List<SharedInstructionPart>>,
)
