/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.websocket

import de.flavormate.core.auth.services.AuthTokenService
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.recipe.daos.models.RecipeEntity
import de.flavormate.testing.TestAccount
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.awaitLiveUpdate
import de.flavormate.testing.connectLiveUpdates
import de.flavormate.testing.createBook
import de.flavormate.testing.createDraft
import de.flavormate.testing.createRecipe
import de.flavormate.testing.fillDraft
import de.flavormate.testing.getJson
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.publishDraft
import de.flavormate.testing.uploadDraftImage
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Clients load the content as soon as they get a message, so the change has to be visible */
@QuarkusTest
class LiveUpdatesTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var tokenService: AuthTokenService

  private lateinit var account: TestAccount

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    account = accounts.create()
    token = login(account).access
  }

  @Test
  fun `published recipes are visible with their image`() {
    val draftId = createDraft(token)
    fillDraft(token, draftId)
    uploadDraftImage(token, draftId)

    val (message, status) =
      awaitLiveUpdate(
        token,
        "/v3/websocket/common",
        onMessage = {
          val path =
            getJson(token, "/v3/accounts/${account.id}/recipes").getString("data[0].cover.path")
          givenToken(token).get("$path?resolution=Original").statusCode
        },
      ) {
        publishDraft(token, draftId)
      }

    assertThat(message).isEqualTo("NewRecipes")
    assertThat(status).isEqualTo(200)
  }

  @Test
  fun `deleted recipes are gone`() {
    val recipeId = createRecipe(token)

    val (message, status) =
      awaitLiveUpdate(
        token,
        "/v3/websocket/common",
        onMessage = { givenToken(token).get("/v3/recipes/$recipeId?language=en").statusCode },
      ) {
        givenToken(token).delete("/v3/recipes/$recipeId").then().statusCode(200)
      }

    assertThat(message).isEqualTo("NewRecipes")
    assertThat(status).isEqualTo(404)
  }

  @Test
  fun `books contain added recipes`() {
    val recipeId = createRecipe(token)
    val bookId = createBook(token)

    val (message, recipes) =
      awaitLiveUpdate(
        token,
        "/v3/websocket/book/$bookId",
        onMessage = { getJson(token, "/v3/books/$bookId/recipes").getList<String>("data.id") },
      ) {
        givenToken(token).put("/v3/books/$bookId/recipes/$recipeId").then().statusCode(204)
      }

    assertThat(message).isEqualTo("Updated")
    assertThat(recipes).containsExactly(recipeId)
  }

  @Test
  fun `subscribers are told when a book changes`() {
    val bookId = createBook(token, visible = true)
    val book = "/v3/books/$bookId"
    val subscriber = login(accounts.create()).access
    givenToken(subscriber).put("$book/subscriber").then().statusCode(204)

    fun <T> await(
      onMessage: () -> T,
      action: () -> Unit,
    ) = awaitLiveUpdate(subscriber, "/v3/websocket/book/$bookId", onMessage, action)

    fun status() = givenToken(subscriber).get(book).statusCode

    val renamed =
      await({ getJson(subscriber, book).getString("label") }) {
        givenJson(token, mapOf("label" to "Baking")).put(book).then().statusCode(204)
      }
    assertThat(renamed).isEqualTo("Updated" to "Baking")

    val hidden =
      await(::status) {
        givenJson(token, mapOf("visible" to false)).put(book).then().statusCode(204)
      }
    assertThat(hidden).isEqualTo("Updated" to 403)
  }

  @Test
  fun `subscribers are told when a book is deleted`() {
    val bookId = createBook(token, visible = true)
    val subscriber = login(accounts.create()).access
    givenToken(subscriber).put("/v3/books/$bookId/subscriber").then().statusCode(204)

    val deleted =
      awaitLiveUpdate(
        subscriber,
        "/v3/websocket/book/$bookId",
        onMessage = { givenToken(subscriber).get("/v3/books/$bookId").statusCode },
      ) {
        givenToken(token).delete("/v3/books/$bookId").then().statusCode(200)
      }

    assertThat(deleted).isEqualTo("Updated" to 404)
  }

  @Test
  fun `only access tokens can connect`() {
    val bookId = createBook(token)
    val recipe = RecipeEntity()
    val shareToken =
      QuarkusTransaction.requiringNew().call {
        tokenService.createAndSaveShareToken(accountRepository.findById(account.id)!!, recipe)
      }
    val refreshToken = login(account).refresh

    for (path in listOf("/v3/websocket/common", "/v3/websocket/book/$bookId")) {
      assertThat(connectLiveUpdates(token, path)).isEqualTo(101)
      assertThat(connectLiveUpdates(shareToken, path)).isEqualTo(403)
      assertThat(connectLiveUpdates(refreshToken, path)).isEqualTo(403)
    }
  }
}
