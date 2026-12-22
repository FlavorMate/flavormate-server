/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.admin

import de.flavormate.core.auth.repositories.AccountSessionRepository
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.book.repositories.BookRepository
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.requestLogin
import io.quarkus.test.junit.QuarkusTest
import io.restassured.http.ContentType
import io.restassured.specification.RequestSpecification
import jakarta.inject.Inject
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

@QuarkusTest
class AdminAccountTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var sessionRepository: AccountSessionRepository

  @Inject lateinit var recipeRepository: RecipeRepository

  @Inject lateinit var bookRepository: BookRepository

  private val adminToken by lazy { login(ADMIN_USERNAME, ADMIN_PASSWORD).access }

  @Test
  fun `deletes accounts that have logged in`() {
    val account = accounts.create()
    val other = accounts.create()
    val tokens = login(account)
    val otherTokens = login(other)

    givenToken(adminToken).delete("/v3/admin/account/${account.id}").then().statusCode(204)

    assertThat(accountRepository.count("id = ?1", account.id)).isZero()
    assertThat(sessionRepository.count("accountId = ?1", account.id)).isZero()
    requestLogin(account.username, account.password).then().statusCode(404)
    givenToken(tokens.refresh).post("/v3/auth/refresh").then().statusCode(404)
    // Other accounts stay logged in
    givenToken(otherTokens.refresh).post("/v3/auth/refresh").then().statusCode(200)
  }

  @Test
  fun `deletes everything that belongs to the account`() {
    val account = accounts.create()
    val token = login(account).access
    val recipeId = createRecipe(token)
    val bookId = givenJson(token).body(mapOf("label" to "Book")).post("/v3/books").asString()
    givenToken(token).put("/v3/books/$bookId/recipes/$recipeId").then().statusCode(204)
    // Creates a token in the database
    givenToken(token).post("/v3/share/$recipeId").then().statusCode(200)
    // Creates a draft
    givenToken(token).post("/v3/recipe-drafts").then().statusCode(200)

    givenToken(adminToken).delete("/v3/admin/account/${account.id}").then().statusCode(204)

    assertThat(accountRepository.count("id = ?1", account.id)).isZero()
    assertThat(recipeRepository.count("id = ?1", recipeId)).isZero()
    assertThat(bookRepository.count("id = ?1", bookId)).isZero()
  }

  @Test
  fun `only admins can delete accounts`() {
    val account = accounts.create()
    val userToken = login(accounts.create()).access

    givenToken(userToken).delete("/v3/admin/account/${account.id}").then().statusCode(403)

    assertThat(accountRepository.count("id = ?1", account.id)).isEqualTo(1)
  }

  private fun createRecipe(token: String): String {
    val draftId = givenToken(token).post("/v3/recipe-drafts").asString()
    val groupId = mapOf("id" to UUID.randomUUID().toString())
    val draft =
      mapOf(
        "label" to "Recipe",
        "course" to "MainDish",
        "diet" to "Vegan",
        "serving" to mapOf("amount" to 1, "label" to "Portion"),
        "tags" to listOf("tag-$draftId"),
      )
    val groups =
      mapOf("instructionGroups" to listOf(groupId), "ingredientGroups" to listOf(groupId))
    val items =
      mapOf(
        "instructionGroups" to listOf(groupId + ("instructions" to listOf(createItem()))),
        "ingredientGroups" to listOf(groupId + ("ingredients" to listOf(createItem()))),
      )

    for (update in listOf(draft, groups, items)) {
      givenJson(token).body(update).put("/v3/recipe-drafts/$draftId").then().statusCode(204)
    }

    return givenToken(token)
      .post("/v3/recipe-drafts/$draftId")
      .then()
      .statusCode(200)
      .extract()
      .asString()
  }

  private fun createItem() = mapOf("id" to UUID.randomUUID().toString(), "label" to "Item")

  private fun givenJson(token: String): RequestSpecification =
    givenToken(token).contentType(ContentType.JSON)
}
