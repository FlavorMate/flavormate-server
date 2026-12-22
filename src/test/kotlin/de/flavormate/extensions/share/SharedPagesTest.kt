/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.extensions.share

import de.flavormate.testing.IsolatedEnvironmentResource.Companion.SERVER_URL
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import io.quarkus.test.junit.QuarkusTest
import io.restassured.RestAssured.given
import io.restassured.path.json.JsonPath
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** Public pages that contain the text of a recipe, which can be written by any user */
@QuarkusTest
class SharedPagesTest {
  @Inject lateinit var accounts: TestAccounts

  @Test
  fun `the share page does not run code from a recipe`() {
    val token = login(accounts.create()).access
    val shortUrl = create(token, "/v3/share/${createMaliciousRecipe(token)}")
    val url =
      given().redirects().follow(false).get(shortUrl.removePrefix(SERVER_URL)).header("Location")

    assertIsSafe(getPage(url))
  }

  @Test
  fun `the bring page does not run code from a recipe`() {
    val token = login(accounts.create()).access

    assertIsSafe(getPage(create(token, "/v3/bring/${createMaliciousRecipe(token)}")))
  }

  private fun createMaliciousRecipe(token: String) =
    createRecipe(token, label = LABEL, instructions = listOf(LABEL))

  private fun create(
    token: String,
    path: String,
  ): String = givenToken(token).post(path).then().statusCode(200).extract().asString()

  private fun getPage(url: String): String =
    given().get(url.removePrefix(SERVER_URL)).then().statusCode(200).extract().asString()

  private fun assertIsSafe(html: String) {
    assertThat(html).doesNotContain("<script>alert", "<!--<script")

    // The data itself must not change
    val json =
      html.substringAfter("""<script type="application/ld+json">""").substringBefore("</script>")
    assertThat(JsonPath(json).getString("name")).isEqualTo(LABEL)
  }

  companion object {
    private const val LABEL = """Soup </script><script>alert("1 & 2")</script> <!--<script>"""
  }
}
