/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.admin

import de.flavormate.core.auth.repositories.AccountSessionRepository
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.features.book.repositories.BookRepository
import de.flavormate.features.recipe.repositories.RecipeFileRepository
import de.flavormate.features.recipe.repositories.RecipeRepository
import de.flavormate.features.recipeDraft.repositories.RecipeDraftFileRepository
import de.flavormate.features.role.enums.RoleTypes
import de.flavormate.features.role.repositories.RoleRepository
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.NEW_PASSWORD
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createBook
import de.flavormate.testing.createDraft
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.editRecipe
import de.flavormate.testing.getJson
import de.flavormate.testing.getRecipe
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.newId
import de.flavormate.testing.publishDraft
import de.flavormate.testing.requestLogin
import de.flavormate.testing.requestRefresh
import de.flavormate.testing.uploadDraftImage
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

@QuarkusTest
class AdminAccountTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var sessionRepository: AccountSessionRepository

  @Inject lateinit var recipeRepository: RecipeRepository

  @Inject lateinit var roleRepository: RoleRepository

  @Inject lateinit var recipeFileRepository: RecipeFileRepository

  @Inject lateinit var draftFileRepository: RecipeDraftFileRepository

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
    requestLogin(account.username, account.password).then().statusCode(401)
    givenToken(tokens.refresh).post("/v3/auth/refresh").then().statusCode(404)
    // Other accounts stay logged in
    givenToken(otherTokens.refresh).post("/v3/auth/refresh").then().statusCode(200)
  }

  @Test
  fun `setting a password ends all sessions of the account`() {
    val account = accounts.create()
    val tokens = login(account)
    val other = login(accounts.create())

    givenJson(adminToken, mapOf("password" to NEW_PASSWORD))
      .put("/v3/admin/account/${account.id}")
      .then()
      .statusCode(204)

    requestRefresh(tokens).then().statusCode(401)
    requestLogin(account.username, account.password).then().statusCode(401)
    requestLogin(account.username, NEW_PASSWORD).then().statusCode(200)
    requestRefresh(other).then().statusCode(200)
  }

  @Test
  fun `passwords are only accepted as json object`() {
    val account = accounts.create()
    val path = "/v3/admin/account/${account.id}"

    givenJson(adminToken, "\"$NEW_PASSWORD\"").put(path).then().statusCode(400)
    givenToken(adminToken)
      .contentType("text/plain")
      .body(NEW_PASSWORD)
      .put(path)
      .then()
      .statusCode(415)

    requestLogin(account.username, account.password).then().statusCode(200)
  }

  @Test
  fun `new accounts can log in`() {
    val username = "new-${newId()}"

    createAccount(username, NEW_PASSWORD, " $username@example.org ").then().statusCode(204)

    requestLogin(username, NEW_PASSWORD).then().statusCode(200)
    assertThat(accountRepository.findByUsername(username)?.email).isEqualTo("$username@example.org")
  }

  @Test
  fun `passwords and email addresses are checked`() {
    val username = "new-${newId()}"

    createAccount(username, "", "$username@example.org").then().statusCode(400)
    createAccount(username, "password", "$username@example.org").then().statusCode(400)
    createAccount(username, NEW_PASSWORD, "").then().statusCode(400)
    createAccount(username, NEW_PASSWORD, "example.org").then().statusCode(400)
    assertThat(accountRepository.findByUsername(username)).isNull()

    val account = accounts.create()
    val tokens = login(account)
    for (password in listOf(" ", "password")) {
      givenJson(adminToken, mapOf("password" to password))
        .put("/v3/admin/account/${account.id}")
        .then()
        .statusCode(400)
    }
    requestLogin(account.username, account.password).then().statusCode(200)
    requestRefresh(tokens).then().statusCode(200)
  }

  private fun createAccount(
    username: String,
    password: String,
    email: String,
  ) =
    givenJson(
        adminToken,
        mapOf(
          "username" to username,
          "displayName" to username,
          "password" to password,
          "email" to email,
        ),
      )
      .post("/v3/admin/account")

  @Test
  fun `transferred recipes keep their images when the old owner is deleted`() {
    val oldOwner = accounts.create()
    val newOwner = accounts.create()
    val newToken = login(newOwner).access
    val recipeId = createRecipeWithImage(login(oldOwner).access)
    val fileId = getRecipe(newToken, recipeId).getString("cover.id")

    givenJson(adminToken, mapOf("newOwner" to newOwner.id))
      .put("/v3/recipes/$recipeId/transfer")
      .then()
      .statusCode(204)
    givenToken(adminToken).delete("/v3/admin/account/${oldOwner.id}").then().statusCode(204)

    val recipe = getRecipe(newToken, recipeId)
    assertThat(recipe.getList<String>("files.id")).containsExactly(fileId)
    assertThat(recipe.getString("cover.id")).isEqualTo(fileId)
    givenToken(newToken)
      .get("/v3/recipes/$recipeId/files/$fileId?resolution=Original")
      .then()
      .statusCode(200)
  }

  @Test
  fun `images added by an admin belong to the owner of the recipe or draft`() {
    val owner = accounts.create()
    val token = login(owner).access
    val recipeId = createRecipe(token)
    val adminDraft = editRecipe(adminToken, recipeId)
    uploadDraftImage(adminToken, adminDraft)
    publishDraft(adminToken, adminDraft)
    val recipeFile = getRecipe(token, recipeId).getList<String>("files.id").single()

    val draftFile = uploadDraftImage(adminToken, createDraft(token))

    assertThat(recipeFileRepository.count("id = ?1 and ownedById = ?2", recipeFile, owner.id))
      .isEqualTo(1)
    assertThat(draftFileRepository.count("id = ?1 and ownedById = ?2", draftFile, owner.id))
      .isEqualTo(1)
  }

  @Test
  fun `deletes everything that belongs to the account`() {
    val account = accounts.create()
    val token = login(account).access
    val recipeId = createRecipe(token)
    val bookId = createBook(token)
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
  fun `accounts can be sorted by their last activity`() {
    // Log in the admin first, who would otherwise have the latest activity
    val token = adminToken
    val never = accounts.create()
    val first = accounts.create()
    val second = accounts.create()
    // The first account has both the oldest and the latest session
    for (account in listOf(first, second, first)) login(account)
    val ids = setOf(never.id, first.id, second.id)

    fun list(
      direction: String,
      pageSize: Int,
    ) =
      getJson(
        token,
        "/v3/admin/accounts?orderBy=LastActivity&orderDirection=$direction&pageSize=$pageSize",
      )

    val descending = list("Descending", -1)
    assertThat(descending.getList<String>("data.id").filter { it in ids })
      .containsExactly(first.id, second.id, never.id)
    val ascending = list("Ascending", -1)
    assertThat(ascending.getList<String>("data.id").filter { it in ids })
      .containsExactly(never.id, second.id, first.id)
    assertThat(ascending.getList<String?>("data.lastActivity").dropWhile { it == null })
      .doesNotContainNull()

    val page = list("Descending", 2)
    assertThat(page.getList<String>("data.id")).containsExactly(first.id, second.id)
    assertThat(page.getLong("metadata.totalElements")).isEqualTo(accountRepository.count())
  }

  @Test
  fun `only admins can delete accounts`() {
    val account = accounts.create()
    val userToken = login(accounts.create()).access

    givenToken(userToken).delete("/v3/admin/account/${account.id}").then().statusCode(403)

    assertThat(accountRepository.count("id = ?1", account.id)).isEqualTo(1)
  }

  @Test
  fun `names are checked and saved without surrounding spaces`() {
    val username = "new-${newId()}"
    val valid = mapOf("password" to NEW_PASSWORD, "email" to "$username@example.org")

    for (names in listOf(" " to username, username to " ")) {
      givenJson(adminToken, valid + mapOf("username" to names.first, "displayName" to names.second))
        .post("/v3/admin/account")
        .then()
        .statusCode(400)
    }
    givenJson(adminToken, valid + mapOf("username" to " $username ", "displayName" to " Anna "))
      .post("/v3/admin/account")
      .then()
      .statusCode(204)

    assertThat(accountRepository.findByUsername(username)?.displayName).isEqualTo("Anna")
  }

  @Test
  fun `names that differ only in their case cannot be created at the same time`() {
    val username = "new-${newId()}"

    val names =
      listOf(username, username.uppercase(), "N" + username.drop(1), "nE" + username.drop(2))
    // New threads use the class loader of the test, unlike those of the common pool
    val statuses =
      Executors.newFixedThreadPool(names.size).use { executor ->
        names
          .map { name ->
            executor.submit(
              Callable { createAccount(name, NEW_PASSWORD, "$name@example.org").statusCode },
            )
          }
          .map { it.get() }
      }

    assertThat(statuses).containsExactlyInAnyOrder(204, 409, 409, 409)
    assertThat(accountRepository.count("lower(username) = ?1", username)).isEqualTo(1)
  }

  @Test
  fun `accounts can be disabled and enabled repeatedly`() {
    val account = accounts.create()

    for (enabled in listOf(false, false, true, true)) {
      givenJson(adminToken, mapOf("enabled" to enabled))
        .put("/v3/admin/account/${account.id}/activeState")
        .then()
        .statusCode(204)
      requestLogin(account.username, account.password).then().statusCode(if (enabled) 200 else 401)
    }

    givenJson(adminToken, mapOf<String, Any>())
      .put("/v3/admin/account/${account.id}/activeState")
      .then()
      .statusCode(400)
  }

  @Test
  fun `unknown accounts are not found`() {
    givenToken(adminToken).delete("/v3/admin/account/unknown").then().statusCode(404)
    givenJson(adminToken, mapOf("enabled" to true))
      .put("/v3/admin/account/unknown/activeState")
      .then()
      .statusCode(404)
  }

  @Test
  fun `the last admin cannot be disabled or deleted`() {
    val id = getJson(adminToken, "/v3/accounts/self").getString("id")
    val path = "/v3/admin/account/$id"

    fun disable(accountId: String) =
      givenJson(adminToken, mapOf("enabled" to false))
        .put("/v3/admin/account/$accountId/activeState")
        .then()

    disable(id).statusCode(409)
    givenToken(adminToken).delete(path).then().statusCode(409)

    // A disabled admin does not count
    val other = accounts.create()
    QuarkusTransaction.requiringNew().run {
      accountRepository.findById(other.id)!!.roles.add(roleRepository.findByRole(RoleTypes.Admin)!!)
    }
    disable(other.id).statusCode(204)
    givenToken(adminToken).delete(path).then().statusCode(409)
    givenToken(adminToken).delete("/v3/admin/account/${other.id}").then().statusCode(204)

    requestLogin(ADMIN_USERNAME, ADMIN_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `roles can be given and taken away`() {
    val account = accounts.create()
    val path = "/v3/admin/account/${account.id}/roles"

    // Repeating a request changes nothing
    repeat(2) { givenToken(adminToken).put("$path/Admin").then().statusCode(204) }
    val tokens = login(account)
    assertThat(getJson(tokens.access, "/v3/accounts/self").getList<String>("roles"))
      .containsExactlyInAnyOrder("User", "Import", "Export", "Admin")
    givenToken(tokens.access).get("/v3/admin/accounts").then().statusCode(200)

    repeat(2) { givenToken(adminToken).delete("$path/Admin").then().statusCode(204) }
    givenToken(adminToken).delete("$path/Import").then().statusCode(204)

    // The session stays, and the renewed token has the new roles
    val renewed =
      requestRefresh(tokens).then().statusCode(200).extract().path<String>("access_token")
    assertThat(getJson(renewed, "/v3/accounts/self").getList<String>("roles"))
      .containsExactlyInAnyOrder("User", "Export")
    givenToken(renewed).get("/v3/admin/accounts").then().statusCode(403)
    givenToken(renewed)
      .multiPart("url", "x")
      .post("/v3/import-export/import/x")
      .then()
      .statusCode(403)
  }

  @Test
  fun `only admins can change roles`() {
    val account = accounts.create()
    val token = login(account).access
    val path = "/v3/admin/account/${account.id}/roles/Admin"

    givenToken(token).put(path).then().statusCode(403)
    givenToken(token).delete(path).then().statusCode(403)
  }

  @ParameterizedTest
  @ValueSource(strings = ["User", "Refresh", "Share", "admin", "Unknown"])
  fun `other roles cannot be changed`(role: String) {
    val path = "/v3/admin/account/${accounts.create().id}/roles/$role"

    givenToken(adminToken).put(path).then().statusCode(400)
    givenToken(adminToken).delete(path).then().statusCode(400)
  }

  @Test
  fun `roles need an existing account`() {
    val path = "/v3/admin/account/unknown/roles/Admin"

    givenToken(adminToken).put(path).then().statusCode(404)
    givenToken(adminToken).delete(path).then().statusCode(404)
  }

  @Test
  fun `one admin always remains`() {
    val id = getJson(adminToken, "/v3/accounts/self").getString("id")
    val first = accounts.create()
    val roles = { account: String -> "/v3/admin/account/$account/roles/Admin" }
    givenToken(adminToken).delete(roles(id)).then().statusCode(409)

    // Both admins try to remove each other at the same time
    givenToken(adminToken).put(roles(first.id)).then().statusCode(204)
    val firstToken = login(first).access
    val requests = listOf(adminToken to first.id, firstToken to id)
    val statuses =
      Executors.newFixedThreadPool(requests.size).use { executor ->
        requests
          .map { (token, target) ->
            executor.submit(Callable { givenToken(token).delete(roles(target)).statusCode })
          }
          .map { it.get() }
      }

    // Give the first admin the role back for the other tests, their tokens are still valid
    givenToken(firstToken).put(roles(id)).then().statusCode(204)
    givenToken(adminToken).delete(roles(first.id)).then().statusCode(204)
    assertThat(statuses).containsExactlyInAnyOrder(204, 409)
  }
}
