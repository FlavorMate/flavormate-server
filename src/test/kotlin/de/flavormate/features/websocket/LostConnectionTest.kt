/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket

import de.flavormate.features.websocket.controllers.BookWebSocket
import de.flavormate.features.websocket.controllers.CommonWebSocket
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createBook
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.websockets.next.OpenConnections
import io.restassured.RestAssured
import jakarta.inject.Inject
import java.net.Socket
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** Phones lose their connection all the time, which is no error of the server */
@QuarkusTest
class LostConnectionTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var connections: OpenConnections

  @Test
  fun `lost connections are closed without an error`() {
    val token = login(accounts.create()).access

    assertClosedSilently(token, "/v3/websocket/common", CommonWebSocket::class.java.name)
    assertClosedSilently(
      token,
      "/v3/websocket/book/${createBook(token)}",
      BookWebSocket::class.java.name,
    )
  }

  private fun assertClosedSilently(
    token: String,
    path: String,
    endpointId: String,
  ) {
    val errors = CopyOnWriteArrayList<String>()
    val handler =
      object : Handler() {
        override fun publish(record: LogRecord) {
          if (record.level.intValue() >= Level.WARNING.intValue()) errors.add(record.message)
        }

        override fun flush() {}

        override fun close() {}
      }
    val logger = Logger.getLogger("io.quarkus.websockets.next")
    val before = connections.findByEndpointId(endpointId).map { it.id() }.toSet()

    fun isOpen() = connections.findByEndpointId(endpointId).any { it.id() !in before }

    logger.addHandler(handler)
    try {
      Socket("localhost", RestAssured.port).use { socket ->
        // Closing the socket resets the connection instead of ending it
        socket.setSoLinger(true, 0)
        socket.getOutputStream().write(createHandshake(token, path))
        assertThat(socket.getInputStream().bufferedReader().readLine()).contains("101")
        await { isOpen() }
      }
      await { !isOpen() }
    } finally {
      logger.removeHandler(handler)
    }

    assertThat(errors).isEmpty()
  }

  private fun createHandshake(
    token: String,
    path: String,
  ) =
    listOf(
        "GET $path HTTP/1.1",
        "Host: localhost",
        "Authorization: Bearer $token",
        "Connection: Upgrade",
        "Upgrade: websocket",
        "Sec-WebSocket-Version: 13",
        "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==",
        "",
        "",
      )
      .joinToString("\r\n")
      .toByteArray()

  private fun await(condition: () -> Boolean) {
    val end = System.nanoTime() + Duration.ofSeconds(10).toNanos()
    while (!condition()) {
      check(System.nanoTime() < end) { "Timeout" }
      Thread.sleep(20)
    }
  }
}
