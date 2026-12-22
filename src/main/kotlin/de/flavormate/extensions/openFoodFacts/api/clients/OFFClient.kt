/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts.api.clients

import de.flavormate.configuration.jackson.CustomObjectMapper
import de.flavormate.extensions.openFoodFacts.api.models.OpenFoodFactsNutriments
import de.flavormate.extensions.openFoodFacts.api.models.OpenFoodFactsResponse
import io.quarkus.info.BuildInfo
import jakarta.enterprise.context.ApplicationScoped
import java.io.IOException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import tools.jackson.core.JacksonException
import tools.jackson.module.kotlin.readValue

@ApplicationScoped
class OFFClient(
  private val buildInfo: BuildInfo,
) {
  protected val baseUrl: String
    get() = "https://world.openfoodfacts.org"

  private val httpClient by lazy {
    HttpClient.newBuilder()
      .connectTimeout(Duration.ofSeconds(5))
      .followRedirects(HttpClient.Redirect.NORMAL)
      .build()
  }

  /**
   * Loads the nutrition values of a product.
   *
   * @param id The barcode of the product.
   * @return The values, or null if the product does not exist.
   * @throws IOException If there was no usable answer, e.g. because of a network problem. The
   *   product might still exist.
   */
  @Throws(IOException::class)
  fun fetchProduct(id: String): OpenFoodFactsNutriments? {
    val barcode = id.trim()

    if (!barcode.matches(BARCODE)) return null

    val request =
      HttpRequest.newBuilder(
          URI("$baseUrl/api/v2/product/$barcode.json?fields=code,nutriments"),
        )
        .header("User-Agent", "FlavorMate/${buildInfo.version()}")
        .timeout(Duration.ofSeconds(10))
        .build()

    val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())

    // Products that do not exist are answered with 404 and a normal body
    if (response.statusCode() != 200 && response.statusCode() != 404) {
      throw IOException("Unexpected status ${response.statusCode()}")
    }

    val body =
      try {
        CustomObjectMapper.instance.readValue<OpenFoodFactsResponse>(response.body())
      } catch (e: JacksonException) {
        throw IOException("Unexpected answer with status ${response.statusCode()}", e)
      }

    if (body.status == 0) return null

    return body.product?.nutriments ?: OpenFoodFactsNutriments()
  }

  companion object {
    private val BARCODE = Regex("[0-9]+")
  }
}
