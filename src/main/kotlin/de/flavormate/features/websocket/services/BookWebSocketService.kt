/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket.services

import de.flavormate.features.book.daos.models.BookEntity
import de.flavormate.features.websocket.controllers.BookWebSocket
import de.flavormate.features.websocket.models.BookViewer
import io.quarkus.logging.Log
import io.quarkus.websockets.next.CloseReason
import io.quarkus.websockets.next.OpenConnections
import jakarta.enterprise.context.ApplicationScoped

/** Works like [CommonWebSocketService] for a single book */
@ApplicationScoped
class BookWebSocketService(
  private val connections: OpenConnections,
) {
  /** Closes the connections of accounts that cannot see the [book] anymore. */
  fun sendUpdated(book: BookEntity) =
    send(book.id) { viewer -> viewer != null && viewer.canSee(book) }

  /** Closes all connections. */
  fun sendDeleted(id: String) = send(id) { false }

  private fun send(
    id: String,
    staysOpen: (BookViewer?) -> Boolean,
  ) {
    connections
      .findByEndpointId(BookWebSocket::class.java.name)
      .filter { it.pathParam("id") == id }
      .forEach { connection ->
        // The message comes first, so that the client loads the book and learns what happened
        val sent = connection.sendText("Updated")
        val result =
          if (staysOpen(connection.userData().get(BookViewer.KEY))) {
            sent
          } else {
            sent.flatMap { connection.close(CloseReason(POLICY_VIOLATION, "Book not accessible")) }
          }

        result.subscribe().with({}) { e ->
          Log.warn("Could not send the update of book $id to a client", e)
        }
      }
  }

  private companion object {
    const val POLICY_VIOLATION = 1008
  }
}
