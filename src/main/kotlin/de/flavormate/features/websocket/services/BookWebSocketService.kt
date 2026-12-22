/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket.services

import de.flavormate.features.websocket.controllers.BookWebSocket
import io.quarkus.logging.Log
import io.quarkus.websockets.next.OpenConnections
import jakarta.enterprise.context.ApplicationScoped

/** Works like [CommonWebSocketService] for a single book */
@ApplicationScoped
class BookWebSocketService(
  private val connections: OpenConnections,
) {
  fun sendMessage(id: String) {
    connections
      .findByEndpointId(BookWebSocket::class.java.name)
      .filter { it.pathParam("id") == id }
      .forEach {
        it.sendText("Updated").subscribe().with({}) { e ->
          Log.warn("Could not send the update of book $id to a client", e)
        }
      }
  }
}
