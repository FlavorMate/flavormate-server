/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.openFoodFacts

import com.sun.net.httpserver.HttpServer
import de.flavormate.extensions.openFoodFacts.api.clients.OFFClient
import de.flavormate.extensions.openFoodFacts.api.models.OpenFoodFactsNutriments
import io.quarkus.info.BuildInfo
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class OFFClientTest {
  private var status = 200

  private var body = ""

  private val requests = mutableListOf<String>()

  private val server =
    HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
      createContext("/") { exchange ->
        requests.add("${exchange.requestURI} ${exchange.requestHeaders.getFirst("User-Agent")}")
        val bytes = body.toByteArray()
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
      }
      start()
    }

  private val client =
    object :
      OFFClient(mock(BuildInfo::class.java).also { `when`(it.version()).thenReturn("1.0") }) {
      override val baseUrl = "http://localhost:${server.address.port}"
    }

  @AfterEach fun stopServer() = server.stop(0)

  @Test
  fun `reads numbers, numbers sent as text and zero`() {
    body =
      """
      {
        "code": "123",
        "status": 1,
        "product": {
          "ingredients_text": "<span class=\"allergen\">Milk</span>",
          "nutriments": {
            "energy-kcal_100g": 539,
            "carbohydrates_100g": "57.5",
            "sugars_100g": " 56.3 ",
            "fiber_100g": 0,
            "salt_100g": "0",
            "fat_100g": "",
            "sodium_100g": "traces",
            "proteins_100g": null
          }
        }
      }
      """

    assertThat(client.fetchProduct("123"))
      .isEqualTo(
        OpenFoodFactsNutriments(
          energyKcal = 539.0,
          carbohydrates = 57.5,
          sugars = 56.3,
          fiber = 0.0,
          salt = 0.0,
        ),
      )
    assertThat(requests.single())
      .startsWith("/api/v2/product/123.json?")
      .endsWith(" FlavorMate/1.0")
  }

  @ParameterizedTest
  @ValueSource(strings = ["{}", """{"nutriments": {}}""", """{"nutriments": null}"""])
  fun `products without values exist`(product: String) {
    body = """{"status": 1, "product": $product}"""

    assertThat(client.fetchProduct("123")).isEqualTo(OpenFoodFactsNutriments())
  }

  @ParameterizedTest
  @ValueSource(ints = [200, 404])
  fun `unknown products return nothing`(status: Int) {
    this.status = status
    body = """{"code": "123", "status": 0, "status_verbose": "product not found"}"""

    assertThat(client.fetchProduct("123")).isNull()
  }

  @ParameterizedTest
  @ValueSource(strings = ["", "abc", "1/../2", "1?a=b", "1 2"])
  fun `only barcodes are requested`(id: String) {
    assertThat(client.fetchProduct(id)).isNull()

    assertThat(requests).isEmpty()
  }

  @ParameterizedTest
  @CsvSource("500, {}", "429, {}", "404, <html></html>", "200, <html></html>", "200, {}")
  fun `other answers are errors`(
    status: Int,
    body: String,
  ) {
    this.status = status
    this.body = body

    assertThatThrownBy { client.fetchProduct("123") }.isInstanceOf(IOException::class.java)
  }

  @Test
  fun `an unreachable server is an error`() {
    server.stop(0)

    assertThatThrownBy { client.fetchProduct("123") }.isInstanceOf(IOException::class.java)
  }
}
