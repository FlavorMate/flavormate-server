/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.highlight

import de.flavormate.core.cron.HighlightCron
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.getJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.time.LocalDate
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** The selection of recipes is covered by HighlightCronTest */
@QuarkusTest
class HighlightTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var highlightCron: HighlightCron

  @Test
  fun `highlights are created and refilled after their recipe was deleted`() {
    val token = login(accounts.create()).access
    val recipeId = createRecipe(token, diet = "Vegan")
    createRecipe(token, diet = "Vegan")

    highlightCron.run()
    assertThat(dates(token)).isEqualTo(expectedDates())

    givenToken(token).delete("/v3/recipes/$recipeId").then().statusCode(204)
    highlightCron.run()
    assertThat(dates(token)).isEqualTo(expectedDates())
  }

  private fun dates(token: String): List<LocalDate> =
    getJson(
        token,
        "/v3/highlights?diet=Vegan&pageSize=-1&orderBy=CreatedOn&orderDirection=Descending",
      )
      .getList<String>("data.date")
      .map(LocalDate::parse)

  private fun expectedDates() = List(14) { LocalDate.now().minusDays(it.toLong()) }
}
