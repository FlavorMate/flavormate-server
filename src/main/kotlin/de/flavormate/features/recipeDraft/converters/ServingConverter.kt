/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft.converters

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.features.recipeDraft.daos.models.RecipeDraftServingEntity
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter
import tools.jackson.module.kotlin.convertValue

/**
 * Converts a `RecipeDraftServingEntity` to a map representation for database storage and restores
 * it from the stored map representation when reading from the database.
 *
 * This converter supports persisting serving information as a JSON-compatible structure by using
 * the configured custom object mapper for serialization and deserialization.
 *
 * Null values are preserved in both conversion directions, allowing absent serving data to remain
 * unset instead of being converted into an empty object.
 */
@Converter
class ServingConverter : AttributeConverter<RecipeDraftServingEntity, Map<String, Any?>> {
  override fun convertToDatabaseColumn(attribute: RecipeDraftServingEntity?): Map<String, Any?>? {
    if (attribute == null) return null
    return CustomObjectMapper.instance.convertValue(attribute)
  }

  override fun convertToEntityAttribute(dbData: Map<String, Any?>?): RecipeDraftServingEntity? {
    if (dbData == null) return null

    return CustomObjectMapper.instance.convertValue(dbData)
  }
}
