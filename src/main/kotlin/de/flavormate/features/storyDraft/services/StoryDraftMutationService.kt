/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.storyDraft.services

import de.flavormate.exceptions.ErrorCode
import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FConflictException
import de.flavormate.exceptions.FForbiddenException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.story.daos.models.StoryEntity
import de.flavormate.features.story.repositories.StoryRepository
import de.flavormate.features.storyDraft.daos.models.StoryDraftEntity
import de.flavormate.features.storyDraft.dtos.models.StoryDraftUpdateDto
import de.flavormate.features.storyDraft.repositories.StoryDraftRepository
import de.flavormate.features.websocket.enums.CommonWebSocketType
import de.flavormate.features.websocket.services.CommonWebSocketService
import de.flavormate.shared.extensions.findByIdForUpdate
import de.flavormate.shared.extensions.trimToNull
import de.flavormate.shared.services.AuthorizationDetails
import de.flavormate.shared.services.TransactionService
import jakarta.enterprise.context.RequestScoped
import kotlin.jvm.optionals.getOrNull

@RequestScoped
class StoryDraftMutationService(
  private val storyRepository: StoryRepository,
  private val recipeRepository: RecipeRepository,
  private val storyDraftRepository: StoryDraftRepository,
  private val authorizationDetails: AuthorizationDetails,
  private val connections: CommonWebSocketService,
  private val transactionService: TransactionService,
) {
  fun postStoryDrafts(): String {
    val self = authorizationDetails.accountRequired

    val draft = StoryDraftEntity.create(account = self).also { storyDraftRepository.persist(it) }

    return draft.id
  }

  // ID

  fun deleteStoryDraftsId(id: String) {
    val story =
      storyDraftRepository.findByIdForUpdate(id)
        ?: throw FNotFoundException(message = "Story not found!")

    if (!authorizationDetails.isAdminOrOwner(story)) {
      throw FForbiddenException(message = "You are not allowed to delete this story!")
    }

    storyDraftRepository.deleteById(id)
  }

  fun putStoryDraftsId(
    id: String,
    form: StoryDraftUpdateDto,
  ) {
    // Clients save while the user types, so requests can overlap
    val entity =
      storyDraftRepository.findByIdForUpdate(id)
        ?: throw FNotFoundException(message = "Story draft not found!")

    if (!authorizationDetails.isAdminOrOwner(entity)) {
      throw FForbiddenException(message = "You are not allowed to update this story draft!")
    }

    form.label?.let { entity.label = it.getOrNull().trimToNull() }
    form.content?.let { entity.content = it.getOrNull().trimToNull() }
    form.recipe?.let {
      val recipe =
        it.getOrNull()?.let { recipeId ->
          recipeRepository.findById(recipeId)
            ?: throw FBadRequestException(message = "Unknown recipe: $recipeId")
        }

      entity.recipe = recipe
    }

    storyDraftRepository.persist(entity)
  }

  /**
   * Returns the id of the story.
   *
   * @param force Replaces the story even if somebody else changed it since the draft was created
   */
  fun postStoryDraftsId(
    id: String,
    force: Boolean,
  ): String {
    transactionService.initialize()

    // Locked, so that sending the request twice does not create two stories
    val draftEntity =
      storyDraftRepository.findByIdForUpdate(id)
        ?: throw FNotFoundException(message = "Story draft not found!")

    if (!authorizationDetails.isAdminOrOwner(draftEntity)) {
      throw FForbiddenException(message = "You are not allowed to create a story from this draft!")
    }

    val missing = buildList {
      if (draftEntity.label.isNullOrBlank()) add("label")
      if (draftEntity.content.isNullOrBlank()) add("content")
      if (draftEntity.recipe == null) add("recipe")
    }

    if (missing.isNotEmpty()) {
      throw FBadRequestException(
        message = "Story draft is incomplete: ${missing.joinToString(", ")}",
        code = ErrorCode.DRAFT_INCOMPLETE,
      )
    }

    val story =
      if (draftEntity.originId == null) {
        createStory(draftEntity)
      } else {
        updateStory(draftEntity, force)
      }

    storyDraftRepository.deleteById(id)

    // Refreshes the frontend stories list
    transactionService.pendingOperations.add {
      connections.sendMessage(CommonWebSocketType.NewStories)
    }

    return story.id
  }

  private fun createStory(draftEntity: StoryDraftEntity): StoryEntity {
    val recipe =
      recipeRepository.findById(draftEntity.recipe!!.id)
        ?: throw FNotFoundException(message = "Recipe not found!")

    return StoryEntity.create(draftEntity.ownedBy)
      .apply {
        this.label = draftEntity.label!!
        this.content = draftEntity.content!!
        this.recipe = recipe
      }
      .also { storyRepository.persist(it) }
  }

  private fun updateStory(
    draftEntity: StoryDraftEntity,
    force: Boolean,
  ): StoryEntity {
    val story =
      storyRepository.findByIdForUpdate(draftEntity.originId!!)
        ?: throw FNotFoundException(message = "Story not found!")

    if (!authorizationDetails.isAdminOrOwner(story)) {
      throw FForbiddenException(message = "You are not allowed to update this story!")
    }

    val originRevision = draftEntity.originRevision
    if (!force && originRevision != null && originRevision != story.revision) {
      throw FConflictException(
        message = "The story was changed by somebody else since this draft was created!",
        code = ErrorCode.CHANGED_MEANWHILE,
      )
    }
    story.revision++

    val recipe =
      recipeRepository.findById(draftEntity.recipe!!.id)
        ?: throw FNotFoundException(message = "Recipe not found!")

    return story
      .apply {
        this.label = draftEntity.label!!
        this.content = draftEntity.content!!
        this.recipe = recipe
      }
      .also { storyRepository.persist(it) }
  }
}
