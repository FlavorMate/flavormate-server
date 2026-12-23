/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import com.sun.net.httpserver.HttpServer
import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.exceptions.FBadRequestException
import io.quarkus.info.BuildInfo
import io.quarkus.runtime.configuration.MemorySize
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.file.Path
import java.util.Optional
import kotlin.io.path.deleteExisting
import kotlin.io.path.readText
import org.apache.hc.core5.net.URIBuilder
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.RETURNS_DEEP_STUBS
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class DownloadServiceTest {
  private val requests = mutableListOf<String>()

  private val server =
    HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
      createContext("/") { exchange ->
        requests.add("${exchange.requestURI} ${exchange.requestHeaders.getFirst("User-Agent")}")
        val path = exchange.requestURI.path
        val body = "0123456789".toByteArray()
        when (path) {
          "/redirect" -> {
            exchange.responseHeaders.add("Location", exchange.requestURI.query)
            exchange.sendResponseHeaders(302, -1)
          }

          "/missing" -> {
            exchange.sendResponseHeaders(404, body.size.toLong())
          }

          // Without the length in advance
          "/chunked" -> {
            exchange.sendResponseHeaders(200, 0)
          }

          else -> {
            exchange.sendResponseHeaders(200, body.size.toLong())
          }
        }
        if (path != "/redirect") exchange.responseBody.write(body)
        exchange.close()
      }
      start()
    }

  private val port = server.address.port

  @AfterEach fun stopServer() = server.stop(0)

  @ParameterizedTest
  @ValueSource(strings = ["localhost", "LOCALHOST", "localhost.", " localhost"])
  fun `allowed hosts can belong to the internal network`(allowed: String) {
    assertThat(download("http://localhost:$port/file", allowed)).isEqualTo("0123456789")

    assertThat(requests).containsExactly("/file FlavorMate/1.0")
  }

  @ParameterizedTest
  @ValueSource(strings = ["localhost", "127.0.0.1", "2130706433", "[::1]", "[::ffff:127.0.0.1]"])
  fun `internal addresses are not requested`(host: String) {
    assertThat(download("http://$host:$port/file")).isNull()

    assertThat(requests).isEmpty()
  }

  @Test
  fun `redirects are checked, too`() {
    assertThat(download("http://localhost:$port/redirect?/file", "localhost"))
      .isEqualTo("0123456789")
    requests.clear()

    assertThat(download("http://localhost:$port/redirect?http://127.0.0.1:$port/file", "localhost"))
      .isNull()

    assertThat(requests).hasSize(1)
  }

  @ParameterizedTest
  @ValueSource(strings = ["file", "chunked"])
  fun `the size is limited`(path: String) {
    assertThat(download("http://localhost:$port/$path", "localhost", maxSize = 10)).isNotNull()
    assertThatThrownBy { download("http://localhost:$port/$path", "localhost", maxSize = 9) }
      .isInstanceOf(FBadRequestException::class.java)
      .hasMessageContaining("9 bytes")
  }

  @Test
  fun `missing files are not downloaded`() {
    assertThat(download("http://localhost:$port/missing", "localhost")).isNull()
  }

  @Test
  fun `files are only downloaded over https`() {
    val file =
      createService("localhost")
        .downloadFile(URIBuilder("http://localhost:$port/file"), createSize(100))

    assertThat(file).isNull()
    assertThat(requests).isEmpty()
  }

  private fun download(
    url: String,
    vararg allowedHosts: String,
    maxSize: Long = 100,
  ): String? =
    createService(*allowedHosts).downloadPage(URIBuilder(url), createSize(maxSize))?.readAndDelete()

  private fun Path.readAndDelete() = readText().also { deleteExisting() }

  private fun createSize(size: Long) = MemorySize.of(size)

  private fun createService(vararg allowedHosts: String): DownloadService {
    val buildInfo = mock(BuildInfo::class.java)
    `when`(buildInfo.version()).thenReturn("1.0")
    val properties = mock(FlavorMateProperties::class.java, RETURNS_DEEP_STUBS)
    `when`(properties.imports().allowedHosts())
      .thenReturn(Optional.of(allowedHosts.toList()).filter { it.isNotEmpty() })

    return DownloadService(buildInfo, properties)
  }
}
