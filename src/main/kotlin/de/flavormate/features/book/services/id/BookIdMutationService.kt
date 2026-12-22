/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.book.services.id

import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.book.dtos.models.BookUpdateDto
import de.flavormate.features.book.repositories.BookRepository
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.websocket.services.BookWebSocketService
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.CoverService
import de.flavormate.shared.services.TransactionService
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class BookIdMutationService(
  private val bookRepository: BookRepository,
  private val recipeRepository: RecipeRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val connectionService: BookWebSocketService,
  private val coverService: CoverService,
  private val transactionService: TransactionService,
) {
  fun putBooksIdSubscriber(id: String) {
    transactionService.initialize()

    val book = bookRepository.findById(id) ?: throw FNotFoundException(message = "Book not found!")

    val self = authorizationDetails.accountRequired

    if (book.ownedById != self.id && !book.visible) {
      throw FForbiddenException(message = "You are not allowed to subscribe to this book!")
    }

    book.toggleSubscriber(self)

    bookRepository.persist(book)

    transactionService.pendingOperations.add {
      connectionService.sendUpdated(book)
    }
  }

  fun putBooksIdRecipe(
    bookId: String,
    recipeId: String,
  ) {
    transactionService.initialize()

    val book =
      bookRepository.findById(bookId) ?: throw FNotFoundException(message = "Book not found!")

    if (!authorizationDetails.isAdminOrOwner(book)) {
      throw FForbiddenException(message = "You are not allowed to toggle recipes in this book!")
    }

    val recipe =
      recipeRepository.findById(recipeId) ?: throw FNotFoundException(message = "Recipe not found!")

    book.toggleRecipe(recipe)

    bookRepository.persist(book)

    coverService.updateCovers()

    transactionService.pendingOperations.add {
      connectionService.sendUpdated(book)
    }
  }

  fun deleteBooksId(id: String): Boolean {
    transactionService.initialize()

    val book = bookRepository.findById(id) ?: throw FNotFoundException(message = "Book not found!")

    if (!authorizationDetails.isAdminOrOwner(book)) {
      throw FForbiddenException(message = "You are not allowed to delete this book!")
    }

    transactionService.pendingOperations.add { connectionService.sendDeleted(id) }

    return bookRepository.deleteById(id)
  }

  fun putBooksId(
    id: String,
    form: BookUpdateDto,
  ) {
    transactionService.initialize()

    val book = bookRepository.findById(id) ?: throw FNotFoundException(message = "Book not found!")

    if (!authorizationDetails.isAdminOrOwner(book)) {
      throw FForbiddenException(message = "You are not allowed to update this book!")
    }

    if (form.label != null && form.label.isPresent) {
      book.label = form.label.get()
    }

    if (form.visible != null && form.visible.isPresent) {
      book.visible = form.visible.get()

      // remove all subscribers if book is not visible
      if (!book.visible) {
        book.subscriber.clear()
      }
    }

    transactionService.pendingOperations.add { connectionService.sendUpdated(book) }
  }
}
