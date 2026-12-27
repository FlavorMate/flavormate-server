/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts.api.models

/**
 * Represents a response from the OpenFoodFacts API.
 *
 * @param product The product information, missing if the product does not exist.
 * @param status `1` if the product was found, otherwise `0`.
 */
data class OpenFoodFactsResponse(
  val product: OpenFoodFactsProduct?,
  val status: Int,
)
