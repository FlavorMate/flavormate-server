/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.importExport.plugins.ldJson.mappers

import de.flavormate.extensions.importExport.models.ieRecipeDraft.IERecipeDraftInstructionGroup
import de.flavormate.extensions.importExport.models.ieRecipeDraft.IERecipeDraftInstructionGroupItem
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonHowToSection
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonHowToStep
import de.flavormate.extensions.importExport.plugins.ldJson.models.types.step.LDJsonStep

object LDJsonInstructionMapper {
  /**
   * Turns sections into groups. Steps between them become groups without a label.
   *
   * Some websites put every step into a section of its own. If these have no names, they are just a
   * list of steps and become a single group.
   */
  fun mapInstructionGroups(input: List<LDJsonStep>): List<IERecipeDraftInstructionGroup> {
    val sections = createSections(input)

    val isPlainList = sections.all { it.name == null && it.itemListElement.size <= 1 }

    if (isPlainList) return listOf(mapGroup(null, sections.flatMap { it.itemListElement }, 0))

    return sections.mapIndexed { index, it -> mapGroup(it.name, it.itemListElement, index) }
  }

  /** Puts steps outside of sections into sections and removes nested ones. */
  private fun createSections(input: List<LDJsonStep>): List<LDJsonHowToSection> {
    val sections = mutableListOf<LDJsonHowToSection>()
    val looseSteps = mutableListOf<LDJsonStep>()

    fun addLooseSteps() {
      if (looseSteps.isEmpty()) return

      sections.add(LDJsonHowToSection(null, null, looseSteps.toList()))
      looseSteps.clear()
    }

    for (step in input) {
      if (step !is LDJsonHowToSection) {
        looseSteps.add(step)
        continue
      }

      addLooseSteps()

      val steps = step.flatten()
      if (step.name != null || steps.isNotEmpty()) {
        sections.add(LDJsonHowToSection(step.name, step.position, steps))
      }
    }

    addLooseSteps()

    return sections
  }

  private fun mapGroup(
    label: String?,
    steps: List<LDJsonStep>,
    index: Int,
  ) =
    IERecipeDraftInstructionGroup(
      label = label,
      index = index,
      instructions =
        steps.filterIsInstance<LDJsonHowToStep>().mapIndexed { stepIndex, step ->
          IERecipeDraftInstructionGroupItem(label = step.text, index = stepIndex)
        },
    )
}
