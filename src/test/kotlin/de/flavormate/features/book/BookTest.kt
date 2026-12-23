/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.book

import de.flavormate.testing.TestAccount
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createBook
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.getJson
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.uniqueLabel
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.util.concurrent.CompletableFuture
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@QuarkusTest
class BookTest {
  @Inject lateinit var accounts: TestAccounts

  private lateinit var owner: TestAccount

  private lateinit var token: String

  private lateinit var otherToken: String

  @BeforeEach
  fun createAccounts() {
    owner = accounts.create()
    token = login(owner).access
    otherToken = login(accounts.create()).access
  }

  @Test
  fun `new books are private`() {
    val label = uniqueLabel("Private")
    val bookId = createBook(token, label)

    for (path in listOf("", "/recipes", "/subscriber", "/recipes/some-recipe")) {
      givenToken(otherToken).get("/v3/books/$bookId$path").then().statusCode(403)
    }
    givenToken(otherToken).put("/v3/books/$bookId/subscriber").then().statusCode(403)
    assertThat(search(otherToken, label)).isEmpty()
    assertThat(
        getJson(otherToken, "/v3/accounts/${owner.id}/books").getList<String>("data.id"),
      )
      .isEmpty()

    assertThat(getJson(token, "/v3/books/$bookId").getBoolean("visible")).isFalse()
    assertThat(search(token, label)).containsExactly(bookId)
  }

  @Test
  fun `visible books can be read but not changed by others`() {
    val label = uniqueLabel("Visible")
    val bookId = createBook(token, label, visible = true)
    val recipeId = createRecipe(token)

    assertThat(getJson(otherToken, "/v3/books/$bookId").getString("label")).isEqualTo(label)
    assertThat(search(otherToken, label)).containsExactly(bookId)
    assertThat(
        getJson(otherToken, "/v3/accounts/${owner.id}/books").getList<String>("data.id"),
      )
      .containsExactly(bookId)

    givenJson(otherToken, mapOf("label" to "x")).put("/v3/books/$bookId").then().statusCode(403)
    givenToken(otherToken).put("/v3/books/$bookId/recipes/$recipeId").then().statusCode(403)
    givenToken(otherToken).delete("/v3/books/$bookId/recipes/$recipeId").then().statusCode(403)
    givenToken(otherToken).get("/v3/books/$bookId/subscribers").then().statusCode(403)
    givenToken(otherToken).delete("/v3/books/$bookId").then().statusCode(403)
  }

  @Test
  fun `recipes can be added and removed`() {
    val bookId = createBook(token)
    val recipeId = createRecipeWithImage(token)
    val path = "/v3/books/$bookId/recipes/$recipeId"

    givenToken(token).put(path).then().statusCode(204)
    assertThat(givenToken(token).get(path).asString()).isEqualTo("true")
    assertThat(getJson(token, "/v3/books/$bookId/recipes").getList<String>("data.id"))
      .containsExactly(recipeId)
    assertThat(getJson(token, "/v3/books/$bookId").getString("cover.id")).isNotNull()

    // Repeating a request changes nothing
    givenToken(token).put(path).then().statusCode(204)
    assertThat(givenToken(token).get(path).asString()).isEqualTo("true")

    repeat(2) { givenToken(token).delete(path).then().statusCode(204) }
    assertThat(givenToken(token).get(path).asString()).isEqualTo("false")
    assertThat(getJson(token, "/v3/books/$bookId").getString("cover")).isNull()
  }

  @Test
  fun `a book is listed once regardless of its subscribers`() {
    val bookId = createBook(token, visible = true)
    val subscribers = List(3) { login(accounts.create()).access }
    for (subscriber in subscribers) subscribe(subscriber, bookId)

    val own = getJson(token, "/v3/books?orderBy=Label")
    assertThat(own.getList<String>("data.id")).containsExactly(bookId)
    assertThat(own.getInt("data[0].subscriberCount")).isEqualTo(3)
    assertThat(own.getInt("metadata.totalElements")).isEqualTo(1)

    val subscribed = getJson(subscribers.first(), "/v3/books")
    assertThat(subscribed.getList<String>("data.id")).containsExactly(bookId)
    assertThat(getJson(subscribers.first(), "/v3/books/own").getList<Any>("data")).isEmpty()
  }

  @Test
  fun `subscriptions can be added and removed`() {
    val bookId = createBook(token, visible = true)

    repeat(2) {
      subscribe(otherToken, bookId)
      assertThat(isSubscribed(bookId)).isEqualTo("true")
    }
    repeat(2) {
      givenToken(otherToken).delete("/v3/books/$bookId/subscriber").then().statusCode(204)
      assertThat(isSubscribed(bookId)).isEqualTo("false")
    }
  }

  @Test
  fun `requests at the same time do not fail`() {
    val bookId = createBook(token, visible = true)
    val recipes = List(3) { createRecipe(token) }

    val requests =
      List(2) { recipes.map { "/v3/books/$bookId/recipes/$it" } + "/v3/books/$bookId/subscriber" }
        .flatten()
        .map { path -> CompletableFuture.supplyAsync { givenToken(token).put(path).statusCode } }

    assertThat(requests.map { it.join() }).containsOnly(204)
    assertThat(getJson(token, "/v3/books/$bookId").getInt("recipeCount")).isEqualTo(3)
    assertThat(getJson(token, "/v3/books/$bookId").getInt("subscriberCount")).isEqualTo(1)
  }

  @Test
  fun `books need a name`() {
    givenJson(token, mapOf("label" to " ")).post("/v3/books").then().statusCode(400)
    val bookId = createBook(token, " Baking ")

    givenJson(token, mapOf("label" to "")).put("/v3/books/$bookId").then().statusCode(400)
    assertThat(getJson(token, "/v3/books/$bookId").getString("label")).isEqualTo("Baking")
  }

  @Test
  fun `only the owner can list the subscribers`() {
    val bookId = createBook(token)
    val path = "/v3/books/$bookId/subscribers"

    assertThat(getJson(token, path).getList<Any>("data")).isEmpty()
    givenToken(otherToken).get(path).then().statusCode(403)

    givenJson(token, mapOf("visible" to true)).put("/v3/books/$bookId").then().statusCode(204)
    subscribe(otherToken, bookId)

    assertThat(getJson(token, path).getList<Any>("data")).hasSize(1)
    givenToken(otherToken).get(path).then().statusCode(403)
  }

  @Test
  fun `hiding a book removes its subscribers`() {
    val bookId = createBook(token, visible = true)
    subscribe(otherToken, bookId)

    givenJson(token, mapOf("visible" to false)).put("/v3/books/$bookId").then().statusCode(204)

    assertThat(getJson(otherToken, "/v3/books").getList<Any>("data")).isEmpty()
    assertThat(getJson(token, "/v3/books/$bookId").getInt("subscriberCount")).isZero()
  }

  @Test
  fun `deleting a book keeps its recipes`() {
    val bookId = createBook(token)
    val recipeId = createRecipe(token)
    givenToken(token).put("/v3/books/$bookId/recipes/$recipeId").then().statusCode(204)

    givenToken(token).delete("/v3/books/$bookId").then().statusCode(204)

    givenToken(token).get("/v3/books/$bookId").then().statusCode(404)
    givenToken(token).get("/v3/recipes/$recipeId?language=en").then().statusCode(200)
  }

  private fun search(
    token: String,
    label: String,
  ): List<String> = getJson(token, "/v3/books/search?query=$label").getList("data.id")

  private fun subscribe(
    token: String,
    bookId: String,
  ) {
    givenToken(token).put("/v3/books/$bookId/subscriber").then().statusCode(204)
  }

  private fun isSubscribed(bookId: String) =
    givenToken(otherToken).get("/v3/books/$bookId/subscriber").asString()
}
