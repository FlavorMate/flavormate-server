/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts

import de.flavormate.extensions.openFoodFacts.api.clients.OFFClient
import de.flavormate.extensions.openFoodFacts.api.models.OpenFoodFactsNutriments
import de.flavormate.extensions.openFoodFacts.dao.models.OFFProductEntity
import de.flavormate.extensions.openFoodFacts.enums.OFFProductState
import de.flavormate.extensions.openFoodFacts.repositories.OFFProductRepository
import de.flavormate.extensions.openFoodFacts.services.OFFService
import de.flavormate.extensions.openFoodFacts.services.OFFService.Companion.MAX_FAILURES_IN_A_ROW
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestIngredient
import de.flavormate.testing.createRecipe
import de.flavormate.testing.getRecipe
import de.flavormate.testing.login
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.InjectMock
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.io.IOException
import java.util.concurrent.ThreadLocalRandom
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`

/** The feature is off in tests, so the job itself does nothing */
@QuarkusTest
class OFFServiceTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var offService: OFFService

  @Inject lateinit var productRepository: OFFProductRepository

  @InjectMock lateinit var offClient: OFFClient

  @Test
  fun `loads the values of new products`() {
    val token = login(accounts.create()).access
    val barcode = newBarcode()
    val recipeId =
      createRecipe(
        token,
        ingredients =
          listOf(TestIngredient("Cola", nutrition = mapOf("openFoodFactsId" to barcode))),
      )
    `when`(offClient.fetchProduct(barcode))
      .thenReturn(OpenFoodFactsNutriments(energyKcal = 44.0, fat = 0.0))

    offService.fetchNewProducts()

    assertThat(stateOf(barcode)).isEqualTo(OFFProductState.Available)
    val nutrition =
      getRecipe(token, recipeId)
        .getMap<String, Any?>("ingredientGroups[0].ingredients[0].nutrition")
    assertThat((nutrition["energyKcal"] as Number).toDouble()).isEqualTo(44.0)
    assertThat((nutrition["fat"] as Number).toDouble()).isZero()
    assertThat(nutrition["salt"]).isNull()
  }

  @Test
  fun `only products that do not exist are given up`() {
    val unknown = createProduct()
    val failing = createProduct()
    `when`(offClient.fetchProduct(failing)).thenThrow(IOException("timeout"))

    offService.fetchNewProducts()

    assertThat(stateOf(unknown)).isEqualTo(OFFProductState.Unavailable)
    assertThat(stateOf(failing)).isEqualTo(OFFProductState.New)
  }

  @Test
  fun `stops when open food facts is not available`() {
    val products = List(MAX_FAILURES_IN_A_ROW + 2) { createProduct() }
    `when`(offClient.fetchProduct(anyString())).thenThrow(IOException("timeout"))

    offService.fetchNewProducts()

    verify(offClient, times(MAX_FAILURES_IN_A_ROW)).fetchProduct(anyString())
    assertThat(products.map { stateOf(it) }).containsOnly(OFFProductState.New)
  }

  private fun newBarcode() = ThreadLocalRandom.current().nextLong(1_000_000_000_000).toString()

  private fun createProduct(): String =
    newBarcode().also {
      QuarkusTransaction.requiringNew().run { productRepository.persist(OFFProductEntity.new(it)) }
    }

  private fun stateOf(id: String): OFFProductState? =
    QuarkusTransaction.requiringNew().call { productRepository.findById(id)?.state }
}
