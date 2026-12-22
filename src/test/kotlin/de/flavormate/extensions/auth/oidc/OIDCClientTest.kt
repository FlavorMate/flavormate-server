/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.auth.oidc

import com.sun.net.httpserver.HttpServer
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FInternalErrorException
import de.flavormate.extensions.auth.oidc.client.OIDCClient
import de.flavormate.extensions.auth.oidc.dao.models.OIDCProviderEntity
import de.flavormate.extensions.auth.oidc.dto.models.OIDCExchangeForm
import java.net.InetAddress
import java.net.InetSocketAddress
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class OIDCClientTest {
  private var status = 200

  private var body = ""

  private val server =
    HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
      createContext("/") { exchange ->
        val bytes = body.toByteArray()
        exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        if (bytes.isNotEmpty()) exchange.responseBody.write(bytes)
        exchange.close()
      }
      start()
    }

  @AfterEach fun stopServer() = server.stop(0)

  @Test
  fun `returns the ID token`() {
    assertThat(exchange(200, """{"access_token": "a", "id_token": "b"}""")).isEqualTo("b")
  }

  // Most providers answer 400, some 401 or 403
  @ParameterizedTest
  @ValueSource(ints = [400, 401, 403])
  fun `a rejected code is a mistake of the client`(status: Int) {
    assertThatThrownBy {
        exchange(status, """{"error": "invalid_grant", "error_description": "Code not valid"}""")
      }
      .isInstanceOf(FBadRequestException::class.java)
      .hasMessageContaining("Code not valid")
  }

  @Test
  fun `a login without the scope openid has no ID token`() {
    assertThatThrownBy { exchange(200, """{"access_token": "a"}""") }
      .isInstanceOf(FBadRequestException::class.java)
      .hasMessageContaining("openid")
  }

  /** The client cannot do anything about a wrong secret or a broken provider */
  @ParameterizedTest
  @CsvSource(
    delimiter = '|',
    value =
      [
        """401 | {"error": "invalid_client"}""",
        """400 | {"error": "unauthorized_client"}""",
        "503 | <html>Unavailable</html>",
        "404 | ''",
        "200 | <html>Welcome</html>",
        "200 | ''",
      ],
  )
  fun `other failures are errors of the server`(
    status: Int,
    body: String,
  ) {
    assertThatThrownBy { exchange(status, body) }.isInstanceOf(FInternalErrorException::class.java)
  }

  @Test
  fun `an unreachable provider is an error of the server`() {
    server.stop(0)

    assertThatThrownBy { exchange(200, "") }.isInstanceOf(FInternalErrorException::class.java)
  }

  private fun exchange(
    status: Int,
    body: String,
  ): String {
    this.status = status
    this.body = body
    val provider =
      OIDCProviderEntity.create("https://auth.example.com", "client").apply {
        urlTokenEndpoint = "http://localhost:${server.address.port}/token"
      }

    return OIDCClient.exchangeToken(
      provider,
      OIDCExchangeForm(
        provider.issuer,
        provider.clientId,
        "code",
        "verifier",
        "flavormate://oauth",
      ),
    )
  }
}
