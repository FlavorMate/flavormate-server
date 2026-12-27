/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.testing

import io.restassured.RestAssured
import java.net.URI
import java.net.http.HttpClient
import java.net.http.WebSocket
import java.net.http.WebSocketHandshakeException
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Connects to a WebSocket, runs [action] and returns the first message together with the result of
 * [onMessage], which is called as soon as the message arrives.
 */
fun <T> awaitLiveUpdate(
  token: String,
  path: String,
  onMessage: () -> T,
  action: () -> Unit,
): Pair<String, T> {
  val result = CompletableFuture<Pair<String, T>>()
  val listener =
    object : WebSocket.Listener {
      override fun onText(
        webSocket: WebSocket,
        data: CharSequence,
        last: Boolean,
      ): CompletionStage<*>? {
        if (!result.isDone) {
          runCatching { data.toString() to onMessage() }
            .onSuccess(result::complete)
            .onFailure(result::completeExceptionally)
        }
        return null
      }
    }

  HttpClient.newHttpClient().use { client ->
    val webSocket =
      client
        .newWebSocketBuilder()
        .header("Authorization", "Bearer $token")
        .buildAsync(URI("ws://localhost:${RestAssured.port}$path"), listener)
        .get(5, TimeUnit.SECONDS)
    // Messages are delivered one after the other
    webSocket.request(10)
    try {
      action()
      return result.get(10, TimeUnit.SECONDS)
    } finally {
      webSocket.abort()
    }
  }
}

/** The status that answers the attempt to connect to a WebSocket, `101` if it is accepted */
fun connectLiveUpdates(
  token: String,
  path: String,
): Int =
  HttpClient.newHttpClient().use { client ->
    try {
      client
        .newWebSocketBuilder()
        .header("Authorization", "Bearer $token")
        .buildAsync(
          URI("ws://localhost:${RestAssured.port}$path"),
          object : WebSocket.Listener {},
        )
        .get(5, TimeUnit.SECONDS)
        .abort()
      101
    } catch (e: ExecutionException) {
      (e.cause as? WebSocketHandshakeException ?: throw e).response.statusCode()
    }
  }

/**
 * Connects to a WebSocket, runs [action] and returns the code with which the server closes the
 * connection, or `null` if it stays open for [timeout].
 */
fun awaitLiveUpdatesClosed(
  token: String,
  path: String,
  timeout: Duration = Duration.ofSeconds(10),
  action: () -> Unit = {},
): Int? {
  val code = CompletableFuture<Int>()
  val listener =
    object : WebSocket.Listener {
      override fun onClose(
        webSocket: WebSocket,
        statusCode: Int,
        reason: String,
      ): CompletionStage<*>? {
        code.complete(statusCode)
        return null
      }
    }

  HttpClient.newHttpClient().use { client ->
    val webSocket =
      client
        .newWebSocketBuilder()
        .header("Authorization", "Bearer $token")
        .buildAsync(URI("ws://localhost:${RestAssured.port}$path"), listener)
        .get(5, TimeUnit.SECONDS)
    webSocket.request(10)
    try {
      action()
      return code.get(timeout.toMillis(), TimeUnit.MILLISECONDS)
    } catch (_: TimeoutException) {
      return null
    } finally {
      webSocket.abort()
    }
  }
}
