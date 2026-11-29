/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.converters

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.features.recipeDraft.daos.models.ingredients.RecipeDraftIngredientGroupEntity
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter
import tools.jackson.module.kotlin.convertValue

/**
 * Converts recipe draft ingredient groups between entity objects and database-storable map
 * structures.
 *
 * This converter serializes a list of `RecipeDraftIngredientGroupEntity` instances into a
 * JSON-compatible list of maps for persistence, and reconstructs the entity list from that stored
 * representation when loading data from the database.
 *
 * Conversion is delegated to the configured custom object mapper, ensuring consistent mapping rules
 * for serialization and deserialization. Null values are preserved in both directions, allowing
 * absent ingredient group data to remain unset.
 */
@Converter
class IngredientGroupDraftConverter :
  AttributeConverter<List<RecipeDraftIngredientGroupEntity>, List<Map<String, Any?>>> {
  override fun convertToDatabaseColumn(
    attribute: List<RecipeDraftIngredientGroupEntity>?,
  ): List<Map<String, Any?>>? {
    if (attribute == null) return null
    return CustomObjectMapper.instance.convertValue(attribute)
  }

  override fun convertToEntityAttribute(
    dbData: List<Map<String, Any?>>?,
  ): List<RecipeDraftIngredientGroupEntity>? {
    if (dbData == null) return null

    return CustomObjectMapper.instance.convertValue(dbData)
  }
}
