/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.core.auth.repositories.AccountSessionRepository
import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.account.dao.models.AccountEntity
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.book.repositories.BookRepository
import de.flavormate.features.recipe.repositories.RecipeRatingRepository
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.story.repositories.StoryRepository
import de.flavormate.features.websocket.enums.CommonWebSocketType
import de.flavormate.features.websocket.services.BookWebSocketService
import de.flavormate.features.websocket.services.CommonWebSocketService
import de.flavormate.shared.extensions.findByIdForUpdate
import jakarta.enterprise.context.ApplicationScoped

/**
 * Deletes accounts with everything that belongs to them. Checking whether the account may be
 * deleted is up to the caller. Image files are removed by the nightly files job.
 */
@ApplicationScoped
class AccountDeleteService(
  private val accountRepository: AccountRepository,
  private val accountSessionRepository: AccountSessionRepository,
  private val coverService: CoverService,
  private val lockService: LockService,
  private val bookRepository: BookRepository,
  private val recipeRepository: RecipeRepository,
  private val ratingRepository: RecipeRatingRepository,
  private val storyRepository: StoryRepository,
  private val commonConnections: CommonWebSocketService,
  private val bookConnections: BookWebSocketService,
  private val transactionService: TransactionService,
) {
  fun deleteAccount(id: String) {
    val account =
      accountRepository.findByIdForUpdate(id)
        ?: throw FNotFoundException(message = "Account not found!")

    requireOtherAdmin(account)

    announceDeletion(id)

    // Everything else is deleted by the database, but sessions block the deletion of their account
    accountSessionRepository.deleteByAccountId(id)
    // Not deleteById(): Hibernate would delete the avatar itself and remove its owner first, which
    // the database rejects
    accountRepository.delete("id = ?1", id)
    coverService.updateCovers()
  }

  /** Tells other clients what disappears. Has to look for it before it is deleted. */
  private fun announceDeletion(id: String) {
    transactionService.initialize()

    val ownBooks = bookRepository.findIdsByOwner(id)
    val otherBooks = bookRepository.findOthersWithContentOf(id)
    val hasRecipes = recipeRepository.count("ownedById = ?1", id) > 0
    val hasStories = storyRepository.count("ownedById = ?1", id) > 0
    val hasRatings = ratingRepository.count("id.accountId = ?1", id) > 0

    transactionService.pendingOperations.add {
      if (hasRecipes) commonConnections.sendMessage(CommonWebSocketType.NewRecipes)
      if (hasStories) commonConnections.sendMessage(CommonWebSocketType.NewStories)
      if (hasRatings) commonConnections.sendMessage(CommonWebSocketType.NewRatings)
      ownBooks.forEach(bookConnections::sendDeleted)
      otherBooks.forEach(bookConnections::sendUpdated)
    }
  }

  /** The server creates an admin only if there are no accounts, so one has to remain. */
  fun requireOtherAdmin(account: AccountEntity) {
    if (account.roles.none { it.role == RoleTypes.Admin }) return

    lockService.lock("admins")
    if (!accountRepository.existsActiveAdminExcept(account.id)) {
      throw FConflictException(
        message = "The last admin cannot be disabled, deleted or lose this role!",
        code = ErrorCode.LAST_ADMIN,
      )
    }
  }
}
