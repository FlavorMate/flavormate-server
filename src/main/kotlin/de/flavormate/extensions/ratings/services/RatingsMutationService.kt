/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.ratings.services

import de.flavormate.exceptions.FBadRequestException
import de.flavormate.exceptions.FNotFoundException
import de.flavormate.extensions.ratings.daos.RatingEntity
import de.flavormate.extensions.ratings.dtos.RecipeRatingFormDto
import de.flavormate.features.recipe.repositories.RecipeRatingRepository
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.shared.services.AuthorizationDetails
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class RatingsMutationService(
  private val authorizationDetails: AuthorizationDetails,
  private val recipeRepository: RecipeRepository,
  private val ratingRepository: RecipeRatingRepository,
) {
  fun putRecipesIdRating(
    recipeId: String,
    form: RecipeRatingFormDto,
  ) {
    if (form.rating !in ALLOWED_RATINGS) {
      throw FBadRequestException(message = "Rating must be a whole number from 1 to 5!")
    }

    val recipe =
      recipeRepository.findById(recipeId) ?: throw FNotFoundException(message = "Recipe not found!")

    val account = authorizationDetails.accountRequired

    val rating =
      ratingRepository.findByAccountAndRecipe(accountId = account.id, recipeId = recipe.id)
        ?: RatingEntity.create(account = account, recipe = recipe, rating = form.rating)

    rating.rating = form.rating

    ratingRepository.persist(rating)
  }

  fun deleteRecipesIdRating(recipeId: String) {
    recipeRepository.findById(recipeId) ?: throw FNotFoundException(message = "Recipe not found!")

    val account = authorizationDetails.accountRequired

    ratingRepository.deleteByAccountAndRecipe(accountId = account.id, recipeId = recipeId)
  }

  companion object {
    private val ALLOWED_RATINGS = setOf(1.0, 2.0, 3.0, 4.0, 5.0)
  }
}
