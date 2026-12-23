/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.book.services.id

import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.book.daos.models.BookEntity
import de.flavormate.features.book.dtos.models.BookUpdateDto
import de.flavormate.features.book.repositories.BookRepository
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.websocket.services.BookWebSocketService
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.CoverService
import de.flavormate.shared.services.TransactionService
import de.flavormate.utils.ValidatorUtils
import jakarta.enterprise.context.RequestScoped
import jakarta.persistence.LockModeType

@RequestScoped
class BookIdMutationService(
  private val bookRepository: BookRepository,
  private val recipeRepository: RecipeRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val connectionService: BookWebSocketService,
  private val coverService: CoverService,
  private val transactionService: TransactionService,
) {
  fun putBooksIdSubscriber(id: String) = updateSubscriber(id, BookEntity::addSubscriber)

  fun deleteBooksIdSubscriber(id: String) = updateSubscriber(id, BookEntity::removeSubscriber)

  /** @param change Returns whether the book has changed. */
  private fun updateSubscriber(
    id: String,
    change: BookEntity.(AccountEntity) -> Boolean,
  ) {
    transactionService.initialize()

    val book = findBookForUpdate(id)

    val self = authorizationDetails.accountRequired

    if (book.ownedById != self.id && !book.visible) {
      throw FForbiddenException(message = "You are not allowed to subscribe to this book!")
    }

    if (!book.change(self)) return

    bookRepository.persist(book)

    transactionService.pendingOperations.add {
      connectionService.sendUpdated(book)
    }
  }

  fun putBooksIdRecipe(
    bookId: String,
    recipeId: String,
  ) = updateRecipe(bookId, recipeId, BookEntity::addRecipe)

  fun deleteBooksIdRecipe(
    bookId: String,
    recipeId: String,
  ) = updateRecipe(bookId, recipeId, BookEntity::removeRecipe)

  /** @param change Returns whether the book has changed. */
  private fun updateRecipe(
    bookId: String,
    recipeId: String,
    change: BookEntity.(RecipeEntity) -> Boolean,
  ) {
    transactionService.initialize()

    val book = findBookForUpdate(bookId)

    if (!authorizationDetails.isAdminOrOwner(book)) {
      throw FForbiddenException(message = "You are not allowed to change the recipes of this book!")
    }

    val recipe =
      recipeRepository.findById(recipeId) ?: throw FNotFoundException(message = "Recipe not found!")

    if (!book.change(recipe)) return

    bookRepository.persist(book)

    coverService.updateCovers()

    transactionService.pendingOperations.add {
      connectionService.sendUpdated(book)
    }
  }

  /** Several requests at the same time have to wait for each other instead of failing. */
  private fun findBookForUpdate(id: String): BookEntity =
    bookRepository.findById(id, LockModeType.PESSIMISTIC_WRITE)
      ?: throw FNotFoundException(message = "Book not found!")

  fun deleteBooksId(id: String) {
    transactionService.initialize()

    val book = bookRepository.findById(id) ?: throw FNotFoundException(message = "Book not found!")

    if (!authorizationDetails.isAdminOrOwner(book)) {
      throw FForbiddenException(message = "You are not allowed to delete this book!")
    }

    transactionService.pendingOperations.add { connectionService.sendDeleted(id) }

    bookRepository.deleteById(id)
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
      book.label = ValidatorUtils.requireNotBlank(form.label.get(), "label")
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
