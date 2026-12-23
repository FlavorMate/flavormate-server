/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.ratings.services

import de.flavormate.exceptions.FNotFoundException
import de.flavormate.extensions.ratings.dtos.RatingsDto
import de.flavormate.extensions.ratings.repositories.RatingsRepository
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.shared.services.AuthorizationDetails
import jakarta.enterprise.context.RequestScoped

@RequestScoped
class RatingsQueryService(
  private val authorizationDetails: AuthorizationDetails,
  private val recipeRepository: RecipeRepository,
  private val repository: RatingsRepository,
) {
  fun getRecipesIdRating(recipeId: String): RatingsDto? {
    recipeRepository.findById(recipeId) ?: throw FNotFoundException(message = "Recipe not found!")

    val self = authorizationDetails.accountRequired
    return repository.findByRecipeId(accountId = self.id, recipeId = recipeId)
  }
}
