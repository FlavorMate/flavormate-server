/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.story.services

import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.story.repositories.StoryRepository
import de.flavormate.features.storyDraft.daos.mappers.StoryDraftEntityStoryEntityMapper
import de.flavormate.features.storyDraft.repositories.StoryDraftRepository
import de.flavormate.features.websocket.enums.CommonWebSocketType
import de.flavormate.features.websocket.services.CommonWebSocketService
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.TransactionService
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class StoryMutationService(
  private val storyRepository: StoryRepository,
  private val storyDraftRepository: StoryDraftRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val connections: CommonWebSocketService,
  private val transactionService: TransactionService,
) {
  fun deleteStoriesId(id: String): Boolean {
    transactionService.initialize()

    val story = storyRepository.findById(id) ?: throw FNotFoundException("Story not found!")

    if (!authorizationDetails.isAdminOrOwner(story)) {
      throw FForbiddenException(message = "You are not allowed to delete this story!")
    }

    // Refreshes the frontend stories list
    transactionService.pendingOperations.add {
      connections.sendMessage(CommonWebSocketType.NewStories)
    }

    return storyRepository.deleteById(id)
  }

  // Returns the created draft id
  fun editStoriesId(id: String): String {
    val story =
      storyRepository.findById(id) ?: throw FNotFoundException(message = "Story not found!")

    if (!authorizationDetails.isAdminOrOwner(story)) {
      throw FForbiddenException(message = "You are not allowed to create a draft for this story!")
    }

    val self = authorizationDetails.accountRequired

    val originEntity = storyDraftRepository.findByOriginIdAndOwnedBy(id, accountId = self.id)

    if (originEntity != null) return originEntity.id

    val entity =
      StoryDraftEntityStoryEntityMapper.mapNotNullOwned(input = story, account = self).also {
        storyDraftRepository.persist(it)
      }

    return entity.id
  }
}
