/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket.models

import de.flavormate.features.book.daos.models.BookEntity
import io.quarkus.websockets.next.UserData

/** Stored with a connection, because the book can become private while it is open */
data class BookViewer(
  val accountId: String,
  val isAdmin: Boolean,
) {
  fun canSee(book: BookEntity): Boolean = book.visible || isAdmin || book.ownedById == accountId

  companion object {
    val KEY = UserData.TypedKey<BookViewer>("book-viewer")
  }
}
