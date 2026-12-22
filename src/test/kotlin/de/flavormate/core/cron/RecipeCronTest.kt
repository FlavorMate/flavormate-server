/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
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

  @Inject lateinit var accounts: TestAccounts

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
