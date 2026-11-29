/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.converters

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.features.recipeDraft.daos.models.instructions.RecipeDraftInstructionGroupEntity
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter
import tools.jackson.module.kotlin.convertValue

/**
 * Converts recipe draft instruction groups between entity objects and database-storable map
 * structures.
 *
 * This converter serializes a list of `RecipeDraftInstructionGroupEntity` instances into a
 * JSON-compatible list of maps for persistence, and reconstructs the entity list from that stored
 * representation when loading data from the database.
 *
 * Conversion is delegated to the configured custom object mapper, ensuring that the same mapping
 * rules are applied consistently across serialization and deserialization. Null values are
 * preserved in both directions, allowing absent instruction group data to remain unset.
 */
@Converter
class InstructionGroupDraftConverter :
  AttributeConverter<List<RecipeDraftInstructionGroupEntity>, List<Map<String, Any?>>> {
  override fun convertToDatabaseColumn(
    attribute: List<RecipeDraftInstructionGroupEntity>?,
  ): List<Map<String, Any?>>? {
    if (attribute == null) return null
    return CustomObjectMapper.instance.convertValue(attribute)
  }

  override fun convertToEntityAttribute(
    dbData: List<Map<String, Any?>>?,
  ): List<RecipeDraftInstructionGroupEntity>? {
    if (dbData == null) return null

    return CustomObjectMapper.instance.convertValue(dbData)
  }
}
