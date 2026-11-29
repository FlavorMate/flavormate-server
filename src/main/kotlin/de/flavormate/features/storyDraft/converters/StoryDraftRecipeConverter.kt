/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.storyDraft.converters

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.features.storyDraft.daos.models.StoryDraftRecipeEntity
import jakarta.persistence.AttributeConverter
import jakarta.persistence.Converter
import tools.jackson.module.kotlin.convertValue

/**
 * JPA attribute converter for storing and restoring [StoryDraftRecipeEntity] values as a
 * database-compatible map structure.
 *
 * This converter serializes a story draft recipe reference into a [Map] using [CustomObjectMapper],
 * allowing it to be persisted in columns that support structured object values. It also
 * deserializes the stored map back into a [StoryDraftRecipeEntity] when the entity is loaded.
 *
 * Null values are preserved in both conversion directions.
 *
 * @see AttributeConverter
 * @see StoryDraftRecipeEntity
 */
@Converter
class StoryDraftRecipeConverter : AttributeConverter<StoryDraftRecipeEntity, Map<String, Any?>> {
  override fun convertToDatabaseColumn(attribute: StoryDraftRecipeEntity?): Map<String, Any?>? {
    if (attribute == null) return null
    return CustomObjectMapper.instance.convertValue(attribute)
  }

  override fun convertToEntityAttribute(dbData: Map<String, Any?>?): StoryDraftRecipeEntity? {
    if (dbData == null) return null

    return CustomObjectMapper.instance.convertValue(dbData)
  }
}
