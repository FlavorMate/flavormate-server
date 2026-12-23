/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.book.services

import de.flavormate.features.book.daos.models.BookEntity
import de.flavormate.features.book.dtos.models.BookCreateDto
import de.flavormate.features.book.repositories.BookRepository
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.utils.ValidatorUtils
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class BookMutationService(
  private val bookRepository: BookRepository,
  private val authorizationDetails: AuthorizationDetails,
) {
  fun create(form: BookCreateDto): String {
    val self = authorizationDetails.accountRequired
    val book =
      BookEntity.create(account = self, label = ValidatorUtils.requireNotBlank(form.label, "label"))
        .also { bookRepository.persist(it) }

    return book.id
  }
}
