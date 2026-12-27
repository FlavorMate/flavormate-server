/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.services

import de.flavormate.core.cron.FileCron
import de.flavormate.shared.enums.FilePath
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.SeededIds.CATEGORY_CAKES
import de.flavormate.testing.TestAccount
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createBook
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.editRecipe
import de.flavormate.testing.getDraft
import de.flavormate.testing.getJson
import de.flavormate.testing.getRecipe
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.newId
import de.flavormate.testing.publishDraft
import de.flavormate.testing.uploadDraftImage
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.time.Duration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@QuarkusTest
class CoverServiceTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var fileCron: FileCron

  @Inject lateinit var fileService: FileService

  private lateinit var account: TestAccount

  private lateinit var token: String

  private lateinit var bookId: String

  private val tag = "tag-${newId()}"

  @BeforeEach
  fun setUp() {
    account = accounts.create()
    token = login(account).access
    bookId = createBook(token)
  }

  @Test
  fun `deleting the cover recipe selects another one`() {
    val older = addRecipe()
    val newest = addRecipe()
    assertCovers(newest)

    givenToken(token).delete("/v3/recipes/$newest").then().statusCode(204)
    assertCovers(older)

    givenToken(token).delete("/v3/recipes/$older").then().statusCode(204)
    assertThat(bookCover()).isNull()
  }

  @Test
  fun `deleting an account selects recipes of others`() {
    val own = addRecipe()
    val other = accounts.create()
    val others = addRecipe(login(other).access)
    assertCovers(others)

    givenToken(login(ADMIN_USERNAME, ADMIN_PASSWORD).access)
      .delete("/v3/admin/account/${other.id}")
      .then()
      .statusCode(204)

    assertCovers(own)
  }

  @Test
  fun `changed images change the covers`() {
    val withImage = addRecipe()
    val edited = createRecipe(token, tags = listOf(tag), categories = listOf(CATEGORY_CAKES))
    addToBook(edited)
    assertCovers(withImage)

    val addImage = editRecipe(token, edited)
    uploadDraftImage(token, addImage)
    publishDraft(token, addImage)
    assertCovers(edited)

    val removeImage = editRecipe(token, edited)
    val file = getDraft(token, removeImage).getString("files[0].id")
    givenToken(token).delete("/v3/recipe-drafts/$removeImage/files/$file").then().statusCode(204)
    publishDraft(token, removeImage)
    assertCovers(withImage)
  }

  @Test
  fun `the file job replaces covers whose image is missing`() {
    val older = addRecipe()
    val newest = addRecipe()
    deleteImage(getRecipe(token, newest).getString("cover.id"))

    fileCron.clean(Duration.ZERO)

    assertThat(getRecipe(token, newest).getString("cover")).isNull()
    assertCovers(older)
  }

  @Test
  fun `the file job selects another image of the same recipe`() {
    val recipe = addRecipe()
    val first = getRecipe(token, recipe).getString("cover.id")
    val draft = editRecipe(token, recipe)
    uploadDraftImage(token, draft)
    publishDraft(token, draft)
    val second = getRecipe(token, recipe).getString("cover.id")
    assertThat(second).isNotEqualTo(first)
    deleteImage(second)

    fileCron.clean(Duration.ZERO)

    assertThat(getRecipe(token, recipe).getString("cover.id")).isEqualTo(first)
    assertCovers(recipe)
  }

  private fun addRecipe(owner: String = token): String =
    createRecipeWithImage(owner, tags = listOf(tag), categories = listOf(CATEGORY_CAKES))
      .also(::addToBook)

  private fun addToBook(recipeId: String) {
    givenToken(token).put("/v3/books/$bookId/recipes/$recipeId").then().statusCode(204)
  }

  private fun deleteImage(fileId: String) {
    fileService.readPath(FilePath.Recipe, fileId).toFile().deleteRecursively()
  }

  private fun bookCover(): String? = getJson(token, "/v3/books/$bookId").getString("cover.path")

  /** The recipes of this test are the newest of the category, too */
  private fun assertCovers(recipeId: String) {
    val tagCover =
      getJson(token, "/v3/tags?pageSize=-1")
        .getList<Map<String, Any?>>("data")
        .single { it["label"] == tag }["cover"]
        as Map<*, *>?
    val categoryCover =
      getJson(token, "/v3/categories/$CATEGORY_CAKES?language=en").getString("cover.path")

    assertThat(bookCover()).contains(recipeId)
    assertThat(tagCover?.get("path") as String?).contains(recipeId)
    assertThat(categoryCover).contains(recipeId)
  }
}
