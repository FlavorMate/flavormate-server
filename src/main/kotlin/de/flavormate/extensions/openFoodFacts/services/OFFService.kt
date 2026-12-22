/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts.services

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.core.features.enums.FeatureType
import de.flavormate.extensions.openFoodFacts.api.clients.OFFClient
import de.flavormate.extensions.openFoodFacts.api.models.OpenFoodFactsNutriments
import de.flavormate.extensions.openFoodFacts.api.repository.OFFClientStatsRepository
import de.flavormate.extensions.openFoodFacts.enums.OFFProductState
import de.flavormate.extensions.openFoodFacts.repositories.OFFProductRepository
import io.quarkus.logging.Log
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.runtime.Startup
import io.quarkus.scheduler.Scheduled
import jakarta.enterprise.context.ApplicationScoped
import java.io.IOException

@ApplicationScoped
class OFFService(
  private val statsRepository: OFFClientStatsRepository,
  private val productRepository: OFFProductRepository,
  private val offClient: OFFClient,
  flavorMateProperties: FlavorMateProperties,
) {
  private val openFoodFactsEnabled =
    flavorMateProperties.features()[FeatureType.OpenFoodFacts]!!.enabled()

  @Scheduled(cron = "0 0 * * * ?")
  @Startup
  fun fetchProducts() {
    if (!openFoodFactsEnabled) return

    fetchNewProducts()
  }

  /**
   * Loads the values of up to [MAX_PRODUCTS] new products.
   *
   * A product stays new if there was no usable answer, so that a later run tries it again. Several
   * failures in a row mean that Open Food Facts is not available, which ends the run.
   *
   * Every product has its own transaction. A run can take longer than a transaction may.
   */
  fun fetchNewProducts() {
    // The random order prevents products that always fail from blocking the others
    val ids =
      QuarkusTransaction.requiringNew()
        .call { productRepository.findIdsByState(OFFProductState.New) }
        .shuffled()
        .take(MAX_PRODUCTS)

    var failuresInARow = 0

    for (id in ids) {
      if (!countRequest()) return

      try {
        saveProduct(id, offClient.fetchProduct(id))
        failuresInARow = 0
      } catch (e: IOException) {
        Log.error("Failed to fetch product from OFF: $id, ${e.message ?: e::class.simpleName}")

        if (++failuresInARow == MAX_FAILURES_IN_A_ROW) return
      }
    }
  }

  /** Returns false if the limit of requests per minute is reached */
  private fun countRequest(): Boolean =
    QuarkusTransaction.requiringNew().call {
      val stat = statsRepository.findCurrent()

      if (stat.requests >= MAX_REQUESTS_PER_MINUTE) return@call false

      stat.requests++
      statsRepository.persist(stat)

      true
    }

  private fun saveProduct(
    id: String,
    nutriments: OpenFoodFactsNutriments?,
  ) =
    QuarkusTransaction.requiringNew().run {
      // The product might have been deleted in the meantime
      val product = productRepository.findById(id) ?: return@run

      if (nutriments == null) {
        product.state = OFFProductState.Unavailable
        return@run
      }

      product.carbohydrates = nutriments.carbohydrates
      product.energyKcal = nutriments.energyKcal
      product.fat = nutriments.fat
      product.saturatedFat = nutriments.saturatedFat
      product.sugars = nutriments.sugars
      product.fiber = nutriments.fiber
      product.proteins = nutriments.proteins
      product.salt = nutriments.salt
      product.sodium = nutriments.sodium
      product.state = OFFProductState.Available
    }

  companion object {
    private const val MAX_PRODUCTS = 80
    private const val MAX_REQUESTS_PER_MINUTE = 90

    const val MAX_FAILURES_IN_A_ROW = 3
  }
}
