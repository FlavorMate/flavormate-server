/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts.api.models

import com.fasterxml.jackson.annotation.JsonProperty
import de.flavormate.extensions.openFoodFacts.deserializer.OFFDoubleDeserializer
import tools.jackson.databind.annotation.JsonDeserialize

/**
 * Represents the nutritional information of a product as retrieved from the OpenFoodFacts API.
 * Values that are null are unknown.
 *
 * @param carbohydrates The amount of carbohydrates per 100 grams.
 * @param energy_kcal The amount of energy in kilocalories per 100 grams.
 * @param fat The amount of fat per 100 grams.
 * @param fiber The amount of dietary fiber per 100 grams.
 * @param proteins The amount of proteins per 100 grams.
 * @param salt The amount of salt per 100 grams.
 * @param saturatedFat The amount of saturated fat per 100 grams.
 * @param sodium The amount of sodium per 100 grams.
 * @param sugars The amount of sugars per 100 grams.
 */
@JvmRecord
data class OpenFoodFactsNutriments(
  @JsonProperty("carbohydrates_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val carbohydrates: Double? = null,
  @JsonProperty("energy-kcal_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val energyKcal: Double? = null,
  @JsonProperty("fat_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val fat: Double? = null,
  @JsonProperty("fiber_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val fiber: Double? = null,
  @JsonProperty("proteins_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val proteins: Double? = null,
  @JsonProperty("salt_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val salt: Double? = null,
  @JsonProperty("saturated-fat_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val saturatedFat: Double? = null,
  @JsonProperty("sodium_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val sodium: Double? = null,
  @JsonProperty("sugars_100g")
  @JsonDeserialize(using = OFFDoubleDeserializer::class)
  val sugars: Double? = null,
)
