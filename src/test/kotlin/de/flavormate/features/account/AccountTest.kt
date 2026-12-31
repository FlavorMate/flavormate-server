/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.account

import de.flavormate.features.account.repositories.AccountFileRepository
import de.flavormate.features.account.repositories.AccountRepository
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.enums.ImageResolution
import de.flavormate.shared.services.FileService
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.NEW_PASSWORD
import de.flavormate.testing.TestAccount
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestImages
import de.flavormate.testing.createRecipe
import de.flavormate.testing.getJson
import de.flavormate.testing.getRecipe
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.requestLogin
import de.flavormate.testing.requestRefresh
import de.flavormate.testing.toTokens
import io.quarkus.mailer.MockMailbox
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.time.Instant
import kotlin.io.path.exists
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@QuarkusTest
class AccountTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var accountRepository: AccountRepository

  @Inject lateinit var accountFileRepository: AccountFileRepository

  @Inject lateinit var fileService: FileService

  @Inject lateinit var mailbox: MockMailbox

  private lateinit var account: TestAccount

  private lateinit var token: String

  private lateinit var otherToken: String

  @BeforeEach
  fun createAccounts() {
    account = accounts.create()
    token = login(account).access
    otherToken = login(accounts.create()).access
  }

  @Test
  fun `private details are only visible for the account itself`() {
    val self = getJson(token, "/v3/accounts/self")
    assertThat(self.getString("id")).isEqualTo(account.id)
    assertThat(self.getString("email")).isEqualTo(account.email)

    val fields = getJson(otherToken, "/v3/accounts/${account.id}").getMap<String, Any>("").keys
    assertThat(fields).contains("id", "displayName").doesNotContain("email", "roles", "password")
  }

  @Test
  fun `accounts can only be changed by themselves`() {
    val form =
      mapOf(
        "diet" to "Vegan",
        "email" to " new-${account.email} ",
        "oldPassword" to account.password,
      )

    givenJson(otherToken, form).put("/v3/accounts/${account.id}").then().statusCode(403)
    givenJson(token, form).put("/v3/accounts/${account.id}").then().statusCode(204)

    val self = getJson(token, "/v3/accounts/self")
    assertThat(self.getString("diet")).isEqualTo("Vegan")
    assertThat(self.getString("email")).isEqualTo("new-${account.email}")
  }

  @Test
  fun `email addresses can only be used once`() {
    val other = accounts.create()

    givenJson(token, mapOf("email" to other.email, "oldPassword" to account.password))
      .put("/v3/accounts/${account.id}")
      .then()
      .statusCode(409)
    givenJson(token, mapOf("email" to other.email.uppercase(), "oldPassword" to account.password))
      .put("/v3/accounts/${account.id}")
      .then()
      .statusCode(409)
    // Sending the own address again is fine, also in a different case
    for (email in listOf(account.email, account.email.uppercase())) {
      givenJson(token, mapOf("email" to email, "oldPassword" to account.password))
        .put("/v3/accounts/${account.id}")
        .then()
        .statusCode(204)
    }
    assertThat(getJson(token, "/v3/accounts/self").getString("email"))
      .isEqualTo(account.email.uppercase())
  }

  @Test
  fun `changing the password requires the old one`() {
    val path = "/v3/accounts/${account.id}"

    givenJson(token, mapOf("oldPassword" to "wrong", "newPassword" to NEW_PASSWORD))
      .put(path)
      .then()
      .statusCode(409)
    requestLogin(account.username, account.password).then().statusCode(200)

    givenJson(token, mapOf("oldPassword" to account.password, "newPassword" to NEW_PASSWORD))
      .put(path)
      .then()
      .statusCode(204)
    requestLogin(account.username, account.password).then().statusCode(401)
    requestLogin(account.username, NEW_PASSWORD).then().statusCode(200)
  }

  @Test
  fun `new passwords and email addresses are checked`() {
    val path = "/v3/accounts/${account.id}"

    for (password in listOf("", "password")) {
      givenJson(token, mapOf("oldPassword" to account.password, "newPassword" to password))
        .put(path)
        .then()
        .statusCode(400)
    }
    for (email in listOf("", "example.org")) {
      givenJson(token, mapOf("email" to email, "oldPassword" to account.password))
        .put(path)
        .then()
        .statusCode(400)
    }

    requestLogin(account.username, account.password).then().statusCode(200)
    assertThat(getJson(token, "/v3/accounts/self").getString("email")).isEqualTo(account.email)
  }

  @Test
  fun `existing email addresses do not have to be valid`() {
    QuarkusTransaction.requiringNew().run {
      accountRepository.update("email = ?1 where id = ?2", account.id, account.id)
    }

    givenJson(token, mapOf("diet" to "Vegan", "email" to account.id))
      .put("/v3/accounts/${account.id}")
      .then()
      .statusCode(204)

    assertThat(getJson(token, "/v3/accounts/self").getString("diet")).isEqualTo("Vegan")
  }

  @Test
  fun `a rejected change saves nothing`() {
    val before = getJson(token, "/v3/accounts/self")
    val diet = if (before.getString("diet") == "Vegan") "Fish" else "Vegan"

    givenJson(
        token,
        mapOf(
          "diet" to diet,
          "email" to "new-${account.email}",
          "oldPassword" to "wrong",
          "newPassword" to NEW_PASSWORD,
        ),
      )
      .put("/v3/accounts/${account.id}")
      .then()
      .statusCode(409)

    val after = getJson(token, "/v3/accounts/self")
    assertThat(after.getString("diet")).isEqualTo(before.getString("diet"))
    assertThat(after.getString("email")).isEqualTo(account.email)
  }

  @Test
  fun `changing the password ends all other sessions`() {
    val path = "/v3/accounts/${account.id}"
    val current = requestRefresh(login(account)).then().statusCode(200).extract().toTokens()
    val other = login(account)
    val otherAccount = login(accounts.create())

    // Neither a wrong password nor other changes end a session
    givenJson(current.access, mapOf("oldPassword" to "wrong", "newPassword" to NEW_PASSWORD))
      .put(path)
      .then()
      .statusCode(409)
    givenJson(current.access, mapOf("diet" to "Vegan")).put(path).then().statusCode(204)
    val renewed = requestRefresh(other).then().statusCode(200).extract().toTokens()

    givenJson(
        current.access,
        mapOf("oldPassword" to account.password, "newPassword" to NEW_PASSWORD),
      )
      .put(path)
      .then()
      .statusCode(204)

    requestRefresh(renewed).then().statusCode(401)
    requestRefresh(current).then().statusCode(200)
    requestRefresh(otherAccount).then().statusCode(200)
  }

  @Test
  fun `lists the recipes of an account`() {
    val recipeId = createRecipe(token)
    createRecipe(otherToken)

    assertThat(
        getJson(otherToken, "/v3/accounts/${account.id}/recipes").getList<String>("data.id"),
      )
      .containsExactly(recipeId)
  }

  @Test
  fun `an avatar that does not exist cannot be deleted`() {
    givenToken(token).delete("/v3/accounts/${account.id}/avatar").then().statusCode(404)
  }

  // A single test, because creating the sizes of an avatar takes a moment
  @Test
  fun `avatars can be replaced and deleted by their account only`() {
    val path = "/v3/accounts/${account.id}/avatar"
    val first = uploadAvatar()

    givenToken(otherToken).multiPart("file", TestImages.create()).post(path).then().statusCode(403)
    givenToken(otherToken).delete(path).then().statusCode(403)
    assertThat(fileService.readPath(FilePath.AccountAvatar, first)).exists()

    val second = uploadAvatar()
    assertThat(second).isNotEqualTo(first)
    assertThat(fileService.readPath(FilePath.AccountAvatar, first)).doesNotExist()
    givenToken(otherToken)
      .get("$path/$second?resolution=P64")
      .then()
      .statusCode(200)
      .contentType("image/webp")
    // The image has 64 x 48 pixels, so there are no larger versions
    val folder = fileService.readPath(FilePath.AccountAvatar, second)
    assertThat(ImageResolution.planeResolutions.filter { folder.resolve(it.path).exists() })
      .containsExactly(ImageResolution.P16, ImageResolution.P32, ImageResolution.P64)
    givenToken(otherToken).get("$path/$second?resolution=P3072").then().statusCode(200)

    // A file that is not an image keeps the current avatar
    givenToken(token).multiPart("file", TestImages.createBroken()).post(path).then().statusCode(400)
    assertThat(getJson(token, "/v3/accounts/self").getString("avatar.id")).isEqualTo(second)
    givenToken(token).get("$path/$second?resolution=P64").then().statusCode(200)

    givenToken(token).delete(path).then().statusCode(204)
    assertThat(getJson(token, "/v3/accounts/self").getString("avatar")).isNull()
    assertThat(fileService.readPath(FilePath.AccountAvatar, second)).doesNotExist()
  }

  private fun uploadAvatar(): String {
    val avatar =
      givenToken(token)
        .multiPart("file", TestImages.create())
        .post("/v3/accounts/${account.id}/avatar")
        .then()
        .statusCode(200)
        .extract()
        .jsonPath()
        .getMap<String, Any>("")
    // The same object as in the account
    assertThat(avatar).isEqualTo(getJson(token, "/v3/accounts/self").getMap<String, Any>("avatar"))
    return avatar["id"] as String
  }

  @Test
  fun `a new email address needs the password`() {
    val path = "/v3/accounts/${account.id}"
    val email = "new-${account.email}"

    givenJson(token, mapOf("email" to email)).put(path).then().statusCode(400)
    givenJson(token, mapOf("email" to email, "oldPassword" to "wrong"))
      .put(path)
      .then()
      .statusCode(409)
    assertThat(getJson(token, "/v3/accounts/self").getString("email")).isEqualTo(account.email)
    assertThat(mailbox.getMailsSentTo(account.email)).isEmpty()

    // The unchanged address needs no password
    givenJson(token, mapOf("email" to account.email)).put(path).then().statusCode(204)
    assertThat(mailbox.getMailsSentTo(account.email)).isEmpty()
  }

  @Test
  fun `the old address is told about a new one`() {
    val email = "new-${account.email}"

    givenJson(token, mapOf("email" to email, "oldPassword" to account.password))
      .header("Accept-Language", "de")
      .put("/v3/accounts/${account.id}")
      .then()
      .statusCode(204)

    val mail = mailbox.getMailsSentTo(account.email).single()
    assertThat(mail.subject).isEqualTo("FlavorMate: Deine E-Mail-Adresse wurde geändert")
    assertThat(mail.html).contains(account.username).doesNotContain(email)
    assertThat(mail.text).contains(account.username, "Du warst das nicht?").doesNotContain(email)
    assertThat(mailbox.getMailsSentTo(email)).isEmpty()
  }

  @Test
  fun `admins can change the address of others without a password`() {
    val email = "new-${account.email}"

    givenJson(login(ADMIN_USERNAME, ADMIN_PASSWORD).access, mapOf("email" to email))
      .put("/v3/accounts/${account.id}")
      .then()
      .statusCode(204)

    assertThat(getJson(token, "/v3/accounts/self").getString("email")).isEqualTo(email)
    assertThat(mailbox.getMailsSentTo(account.email)).hasSize(1)
  }

  @Test
  fun `a new password is not ignored without the old one`() {
    givenJson(token, mapOf("newPassword" to NEW_PASSWORD))
      .put("/v3/accounts/${account.id}")
      .then()
      .statusCode(400)
  }

  @Test
  fun `times are in utc`() {
    val before = Instant.now().minusSeconds(60)

    for (time in
      listOf(
        getJson(token, "/v3/accounts/self").getString("createdOn"),
        getJson(token, "/v3/auth/sessions").getString("data[0].expiresAt"),
        getJson(token, "/v3/auth/sessions").getString("data[0].createdAt"),
      )) {
      assertThat(time).endsWith("Z")
      assertThat(Instant.parse(time)).isAfter(before)
    }
    assertThat(Instant.parse(getJson(token, "/v3/accounts/self").getString("createdOn")))
      .isBefore(Instant.now().plusSeconds(60))
  }

  @Test
  fun `the display name can be changed`() {
    val path = "/v3/accounts/${account.id}"
    val recipeId = createRecipe(token)

    givenJson(otherToken, mapOf("displayName" to "Ben")).put(path).then().statusCode(403)
    givenJson(token, mapOf("displayName" to " ")).put(path).then().statusCode(400)
    givenJson(token, mapOf("displayName" to " Anna ")).put(path).then().statusCode(204)
    // Other changes keep it
    givenJson(token, mapOf("diet" to "Vegan")).put(path).then().statusCode(204)

    assertThat(getJson(token, "/v3/accounts/self").getString("displayName")).isEqualTo("Anna")
    assertThat(getRecipe(otherToken, recipeId).getString("ownedBy.displayName")).isEqualTo("Anna")
    // The username stays
    requestLogin(account.username, account.password).then().statusCode(200)
  }

  @Test
  fun `accounts can delete themselves with their password`() {
    val path = "/v3/accounts/self/delete"
    val recipeId = createRecipe(token)
    val tokens = login(account)

    givenJson(token, mapOf("password" to "wrong")).post(path).then().statusCode(409)
    givenJson(token, mapOf<String, Any>()).post(path).then().statusCode(400)
    getRecipe(otherToken, recipeId)

    givenJson(token, mapOf("password" to account.password)).post(path).then().statusCode(204)

    requestLogin(account.username, account.password).then().statusCode(401)
    assertThat(requestRefresh(tokens).statusCode).isIn(401, 404)
    assertThat(accountRepository.count("id = ?1", account.id)).isZero()
    givenToken(otherToken).get("/v3/recipes/$recipeId?language=en").then().statusCode(404)
    // The access token is still valid, but there is nothing left to use it for
    givenToken(token).get("/v3/accounts/self").then().statusCode(404)
    givenToken(token).post("/v3/recipe-drafts").then().statusCode(404)
  }

  @Test
  fun `accounts with an avatar can be deleted`() {
    val avatar = uploadAvatar()

    givenJson(token, mapOf("password" to account.password))
      .post("/v3/accounts/self/delete")
      .then()
      .statusCode(204)

    assertThat(accountRepository.count("id = ?1", account.id)).isZero()
    assertThat(accountFileRepository.count("id = ?1", avatar)).isZero()
  }

  @Test
  fun `the last admin cannot delete itself`() {
    val admin = login(ADMIN_USERNAME, ADMIN_PASSWORD).access

    givenJson(admin, mapOf("password" to ADMIN_PASSWORD))
      .post("/v3/accounts/self/delete")
      .then()
      .statusCode(409)

    requestLogin(ADMIN_USERNAME, ADMIN_PASSWORD).then().statusCode(200)
  }
}
