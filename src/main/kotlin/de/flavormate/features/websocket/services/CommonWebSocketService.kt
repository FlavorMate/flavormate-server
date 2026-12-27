/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket.services

import de.flavormate.features.websocket.controllers.CommonWebSocket
import de.flavormate.features.websocket.enums.CommonWebSocketType
import de.flavormate.shared.services.TransactionService
import io.quarkus.logging.Log
import io.quarkus.websockets.next.OpenConnections
import jakarta.enterprise.context.ApplicationScoped

/**
 * Tells all connected clients that something is new. The messages contain no data, so clients have
 * to load the content again. Send them after the change was committed, see [TransactionService].
 */
@ApplicationScoped
class CommonWebSocketService(
  private val connections: OpenConnections,
) {
  fun sendMessage(category: CommonWebSocketType) {
    val connection =
      connections.findByEndpointId(CommonWebSocket::class.java.name).firstOrNull() ?: return

    val broadcast = connection.broadcast()

    // Does not wait, clients with a bad connection must not delay the request
    broadcast.sendText(category.name).subscribe().with({}) {
      Log.warn("Could not send $category to all clients", it)
    }
  }
}
