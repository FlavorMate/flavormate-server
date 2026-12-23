/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.recipe.repositories.RecipeServingRepository
import de.flavormate.features.recipeDraft.repositories.RecipeDraftNutritionRepository
import de.flavormate.features.recipeDraft.repositories.RecipeDraftRepository
import de.flavormate.features.recipeDraft.repositories.RecipeDraftServingRepository
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createDraft
import de.flavormate.testing.createRecipe
import de.flavormate.testing.editRecipe
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class RecipeCronTest {
  @Inject lateinit var recipeCron: RecipeCron

  @Inject lateinit var recipeRepository: RecipeRepository

  @Inject lateinit var servingRepository: RecipeServingRepository

  @Inject lateinit var draftRepository: RecipeDraftRepository

  @Inject lateinit var draftServingRepository: RecipeDraftServingRepository

  @Inject lateinit var draftNutritionRepository: RecipeDraftNutritionRepository

  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `servings are deleted after their recipe or draft`() {
    val token = login(accounts.create()).access
    val recipes = List(2) { createRecipe(token) }
    val drafts = List(2) { createDraft(token) }
    val servings = inTransaction { recipes.map { recipeRepository.findById(it)!!.serving.id } }
    val draftServings = inTransaction { drafts.map { draftRepository.findById(it)!!.serving.id } }
    givenToken(token).delete("/v3/recipes/${recipes[0]}").then().statusCode(204)
    givenToken(token).delete("/v3/recipe-drafts/${drafts[0]}").then().statusCode(204)

    recipeCron.run()

    inTransaction {
      assertThat(servings.map { servingRepository.findById(it) != null })
        .containsExactly(false, true)
      assertThat(draftServings.map { draftServingRepository.findById(it) != null })
        .containsExactly(false, true)
    }
  }

  @Test
  fun `nutrition is deleted after the database deleted its draft`() {
    val token = login(accounts.create()).access
    val recipes = List(2) { createRecipe(token) }
    val drafts = recipes.map { editRecipe(token, it) }
    val nutrition = inTransaction {
      drafts.map {
        val group = draftRepository.findById(it)!!.ingredientGroups.single()
        group.ingredients.single().nutrition.id
      }
    }
    // Also deletes the draft of the recipe
    givenToken(token).delete("/v3/recipes/${recipes[0]}").then().statusCode(204)
    givenToken(token).get("/v3/recipe-drafts/${drafts[0]}?language=en").then().statusCode(404)

    recipeCron.run()

    inTransaction {
      assertThat(nutrition.map { draftNutritionRepository.findById(it) != null })
        .containsExactly(false, true)
    }
  }

  private fun <T : Any> inTransaction(run: () -> T): T =
    QuarkusTransaction.requiringNew().call { run() }

  @Test
  fun `cleans all recipes in one run`() {
    val token = login(accounts.create()).access
    val ids = List(25) { createRecipe(token) }
    // The API rejects or cleans these values, but older versions saved them
    QuarkusTransaction.requiringNew().run {
      recipeRepository.update("description = '  ', url = 'javascript:alert(1)' where id in ?1", ids)
    }

    recipeCron.run()

    QuarkusTransaction.requiringNew().run {
      val recipes = ids.map { recipeRepository.findById(it)!! }
      assertThat(recipes).allMatch { it.description == null }
      assertThat(recipes).allMatch { it.url == null }
    }
  }
}
