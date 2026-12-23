/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket.controllers

import io.quarkus.logging.Log
import io.quarkus.websockets.next.OnError
import io.quarkus.websockets.next.WebSocketConnection
import jakarta.enterprise.context.ApplicationScoped
import java.io.IOException

/**
 * Applies to all WebSockets. Clients often disappear without closing their connection, for example
 * when a phone loses its network. The server closes it by itself and has nothing else to do, so
 * this is not logged as an error.
 */
@ApplicationScoped
class LostConnectionHandler {
  @OnError
  fun onError(
    error: IOException,
    connection: WebSocketConnection,
  ) {
    Log.debug("Lost the connection ${connection.id()} to a client", error)
  }
}
