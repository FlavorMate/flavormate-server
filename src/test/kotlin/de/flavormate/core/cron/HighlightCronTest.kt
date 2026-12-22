/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.core.cron

import de.flavormate.configuration.properties.FlavorMateProperties
import de.flavormate.features.highlight.daos.models.HighlightEntity
import de.flavormate.features.highlight.repositories.HighlightRepository
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.websocket.services.CommonWebSocketService
import de.flavormate.shared.enums.Diet
import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import java.time.Duration
import java.time.LocalDate
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.Mockito.RETURNS_DEEP_STUBS
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

/** Works on lists instead of the database, as the job depends on all existing recipes */
class HighlightCronTest {
  private val today = LocalDate.now()

  @ParameterizedTest
  @ValueSource(ints = [1, 4, 14, 30])
  fun `creates one highlight for each day and diet`(recipeCount: Int) {
    val created = run(createRecipes(recipeCount))

    for (diet in Diet.entries) {
      assertThat(created.filter { it.diet == diet }.map { it.date })
        .containsExactlyInAnyOrderElementsOf(List(DAYS) { today.minusDays(it.toLong()) })
    }
  }

  @ParameterizedTest
  @ValueSource(ints = [4, 14, 30])
  fun `does not repeat a recipe while there are others left`(recipeCount: Int) {
    val created = run(createRecipes(recipeCount)).filter { it.diet == Diet.Vegan }

    val recipes = created.sortedBy { it.date }.map { it.recipe.id }
    assertThat(recipes.windowed(minOf(recipeCount, DAYS))).allSatisfy {
      assertThat(it).doesNotHaveDuplicates()
    }
  }

  @Test
  fun `fills gaps left by deleted recipes`() {
    val recipes = createRecipes(3)
    val gap = today.minusDays(5)
    val existing =
      Diet.entries.flatMap { diet ->
        List(DAYS) { today.minusDays(it.toLong()) }
          .filter { it != gap }
          .mapIndexed { index, date -> HighlightEntity.fromRecipe(date, diet, recipes[index % 3]) }
      }

    val created = run(recipes, existing)

    assertThat(created.map { it.date }).hasSize(Diet.entries.size).containsOnly(gap)
  }

  @Test
  fun `skips diets without recipes`() {
    val recipes = createRecipes(3, Diet.Meat)

    assertThat(run(recipes).map { it.diet }).containsOnly(Diet.Meat)
  }

  private fun createRecipes(
    count: Int,
    diet: Diet = Diet.Vegan,
  ) =
    List(count) {
      RecipeEntity().apply {
        this.label = "Recipe $it"
        this.diet = diet
      }
    }

  private fun run(
    recipes: List<RecipeEntity>,
    existing: List<HighlightEntity> = listOf(),
  ): List<HighlightEntity> {
    val created = mutableListOf<HighlightEntity>()

    val recipeRepository =
      mock(RecipeRepository::class.java) { call ->
        @Suppress("UNCHECKED_CAST")
        val matching = recipes.filter { it.diet in (call.arguments.first() as Set<Diet>) }
        when (call.method.name) {
          "countByDietIn" -> {
            matching.size.toLong()
          }

          "findRandomRecipeByDiet" -> {
            queryOf(matching.randomOrNull())
          }

          "findRandomRecipeByDietExcluding" -> {
            val excluded = call.arguments[1] as Set<*>
            queryOf(matching.filter { it.id !in excluded }.randomOrNull())
          }

          else -> {
            error("Unexpected call of ${call.method.name}")
          }
        }
      }
    val highlightRepository =
      mock(HighlightRepository::class.java) { call ->
        when (call.method.name) {
          "findInRangeByDiet" -> {
            existing.filter { it.diet == call.arguments[1] }
          }

          "deleteOldEntriesById" -> {
            0L
          }

          "persist" -> {
            (call.arguments.first() as Iterable<*>).forEach { created.add(it as HighlightEntity) }
            null
          }

          else -> {
            error("Unexpected call of ${call.method.name}")
          }
        }
      }
    val properties = mock(FlavorMateProperties::class.java, RETURNS_DEEP_STUBS)
    `when`(properties.general().highlights().daysToGenerate()).thenReturn(DAYS.toLong())

    val cron =
      HighlightCron(
        recipeRepository,
        highlightRepository,
        properties,
        mock(CommonWebSocketService::class.java),
      )
    // It used to search forever if all recipes were excluded
    assertTimeoutPreemptively(Duration.ofSeconds(10)) { cron.run() }

    return created
  }

  @Suppress("UNCHECKED_CAST")
  private fun queryOf(recipe: RecipeEntity?): PanacheQuery<RecipeEntity> =
    mock(PanacheQuery::class.java) { recipe } as PanacheQuery<RecipeEntity>

  companion object {
    private const val DAYS = 14
  }
}
