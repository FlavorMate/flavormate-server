/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.recipeDraft

import de.flavormate.core.cron.FileCron
import de.flavormate.shared.enums.FilePath
import de.flavormate.shared.services.FileService
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.TestImages
import de.flavormate.testing.createDraft
import de.flavormate.testing.editRecipe
import de.flavormate.testing.fillDraft
import de.flavormate.testing.getDraft
import de.flavormate.testing.getJson
import de.flavormate.testing.getRecipe
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.publishDraft
import de.flavormate.testing.updateDraft
import de.flavormate.testing.uploadDraftImage
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.random.Random
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@QuarkusTest
class RecipeCoverTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var fileService: FileService

  @Inject lateinit var fileCron: FileCron

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @Test
  fun `the newest image is the cover unless another one is chosen`() {
    val (draftId) = createDraftWithImages(3)
    assertThat(getDraft(token, draftId).getString("cover")).isNull()

    val recipeId = publishDraft(token, draftId)
    assertThat(coverPosition(recipeId)).isEqualTo(2)

    val edited = editRecipe(token, recipeId)
    assertThat(getDraft(token, edited).getString("cover")).isNull()
    uploadDraftImage(token, edited)
    publishDraft(token, edited)
    assertThat(coverPosition(recipeId)).isEqualTo(3)
  }

  @Test
  fun `a chosen cover stays when the recipe is edited`() {
    val (draftId, images) = createDraftWithImages(3)
    updateDraft(token, draftId, "cover" to images[0])
    assertThat(getDraft(token, draftId).getString("cover.id")).isEqualTo(images[0])
    updateDraft(token, draftId, "label" to "Other fields do not change it")

    val recipeId = publishDraft(token, draftId)
    assertThat(coverPosition(recipeId)).isEqualTo(0)

    val edited = editRecipe(token, recipeId)
    val draft = getDraft(token, edited)
    assertThat(draft.getString("cover.id")).isEqualTo(draft.getString("files[0].id"))
    uploadDraftImage(token, edited)
    publishDraft(token, edited)
    assertThat(coverPosition(recipeId)).isEqualTo(0)

    val automatic = editRecipe(token, recipeId)
    updateDraft(token, automatic, "cover" to null)
    publishDraft(token, automatic)
    assertThat(coverPosition(recipeId)).isEqualTo(3)
  }

  @Test
  fun `deleting the chosen cover selects the newest image again`() {
    val (draftId, images) = createDraftWithImages(3)
    updateDraft(token, draftId, "cover" to images[0])

    givenToken(token).delete("/v3/recipe-drafts/$draftId/files/${images[0]}").then().statusCode(204)

    assertThat(getDraft(token, draftId).getString("cover")).isNull()
    assertThat(coverPosition(publishDraft(token, draftId))).isEqualTo(1)
  }

  @Test
  fun `the file job forgets a chosen cover whose image is missing`() {
    val (draftId, images) = createDraftWithImages(2)
    updateDraft(token, draftId, "cover" to images[0])
    val recipeId = publishDraft(token, draftId)
    val edited = editRecipe(token, recipeId)
    val draftCover = getDraft(token, edited).getString("cover.id")
    val cover = getRecipe(token, recipeId).getString("cover.id")
    fileService.readPath(FilePath.Recipe, cover).toFile().deleteRecursively()
    fileService.readPath(FilePath.RecipeDraft, draftCover).toFile().deleteRecursively()

    fileCron.clean(Duration.ZERO)

    assertThat(getRecipe(token, recipeId).getString("cover.id")).isNotNull().isNotEqualTo(cover)
    assertThat(getDraft(token, editRecipe(token, recipeId)).getString("cover")).isNull()
  }

  @Test
  fun `images can be reordered`() {
    val (draftId, images) = createDraftWithImages(3)
    val (first, second, third) = images

    updateDraft(token, draftId, "files" to listOf(third, first, second))
    assertThat(draftImages(draftId)).containsExactly(third, first, second)

    // New images come last, also if the client does not know them yet
    val new = uploadDraftImage(token, draftId)
    assertThat(draftImages(draftId)).containsExactly(third, first, second, new)
    updateDraft(token, draftId, "files" to listOf(second, first))
    assertThat(draftImages(draftId)).containsExactly(second, first, third, new)
    updateDraft(token, draftId, "label" to "Other fields do not change the order")

    updateDraft(token, draftId, "cover" to third)
    val recipeId = publishDraft(token, draftId)
    assertThat(coverPosition(recipeId)).isEqualTo(2)
    val order = recipeImages(recipeId)

    // The first image becomes the last one
    val edited = editRecipe(token, recipeId)
    val expected = draftImages(edited).let { it.drop(1) + it.first() }
    updateDraft(token, edited, "files" to expected)
    assertThat(draftImages(edited)).isEqualTo(expected)
    publishDraft(token, edited)

    assertThat(recipeImages(recipeId)).isEqualTo(order.drop(1) + order.first())
    assertThat(coverPosition(recipeId)).isEqualTo(1)
  }

  @Test
  fun `images can be reordered several times at the same time`() {
    val (draftId, images) = createDraftWithImages(4)
    val orders = List(8) { images.shuffled(Random(it)) }

    val statuses =
      Executors.newFixedThreadPool(orders.size).use { executor ->
        orders
          .map { order ->
            executor.submit(
              Callable {
                givenJson(token, mapOf("files" to order, "cover" to order.first()))
                  .put("/v3/recipe-drafts/$draftId")
                  .statusCode
              },
            )
          }
          .map { it.get() }
      }

    assertThat(statuses).containsOnly(204)
    // One of the orders wins as a whole, together with its cover
    assertThat(draftImages(draftId)).isIn(orders)
    assertThat(getDraft(token, draftId).getString("cover.id")).isEqualTo(draftImages(draftId)[0])
  }

  @Test
  fun `images can be uploaded and deleted at the same time`() {
    val (draftId, images) = createDraftWithImages(3)
    updateDraft(token, draftId, "cover" to images[0])
    val image = TestImages.create()
    val path = "/v3/recipe-drafts/$draftId/files"

    val statuses =
      Executors.newFixedThreadPool(6).use { executor ->
        val uploads =
          List(3) { Callable { givenToken(token).multiPart("file", image).post(path).statusCode } }
        val deletions = images.map { Callable { givenToken(token).delete("$path/$it").statusCode } }
        (uploads + deletions).map { executor.submit(it) }.map { it.get() }
      }

    assertThat(statuses).containsExactly(200, 200, 200, 204, 204, 204)
    val uploaded = draftImages(draftId)
    assertThat(uploaded).hasSize(3).doesNotContainAnyElementsOf(images)
    val order = uploaded.reversed()
    updateDraft(token, draftId, "files" to order)
    assertThat(draftImages(draftId)).isEqualTo(order)
  }

  @Test
  fun `the index has no gaps after images were deleted`() {
    val (draftId, images) = createDraftWithImages(4)
    val path = "/v3/recipe-drafts/$draftId/files"

    givenToken(token).delete("$path/${images[1]}").then().statusCode(204)
    assertThat(draftImages(draftId)).isEqualTo(images - images[1])
    val new = uploadDraftImage(token, draftId)
    assertThat(draftImages(draftId)).isEqualTo(images - images[1] + new)

    val recipeId = publishDraft(token, draftId)
    val order = recipeImages(recipeId)
    val edited = editRecipe(token, recipeId)
    val copy = draftImages(edited)
    fileService.readPath(FilePath.Recipe, order[0]).toFile().deleteRecursively()
    fileService.readPath(FilePath.RecipeDraft, copy[2]).toFile().deleteRecursively()

    fileCron.clean(Duration.ZERO)

    assertThat(recipeImages(recipeId)).isEqualTo(order.drop(1))
    // The copy of the first image was deleted together with its origin
    assertThat(draftImages(edited)).isEqualTo(copy - copy[0] - copy[2])
  }

  @Test
  fun `the index has no gaps after somebody else deleted an image`() {
    val (draftId) = createDraftWithImages(3)
    val recipeId = publishDraft(token, draftId)
    val order = recipeImages(recipeId)
    val edited = editRecipe(token, recipeId)
    val copy = draftImages(edited)
    val admin = login(ADMIN_USERNAME, ADMIN_PASSWORD).access
    val adminDraft = editRecipe(admin, recipeId)
    val first = getDraft(admin, adminDraft).getString("files[0].id")

    givenToken(admin).delete("/v3/recipe-drafts/$adminDraft/files/$first").then().statusCode(204)
    publishDraft(admin, adminDraft)

    assertThat(recipeImages(recipeId)).isEqualTo(order.drop(1))
    assertThat(draftImages(edited)).isEqualTo(copy.drop(1))
  }

  @Test
  fun `images of other drafts are rejected`() {
    val (draftId, images) = createDraftWithImages(2)
    val other = uploadDraftImage(token, createDraft(token))

    for (form in listOf(mapOf("cover" to other), mapOf("files" to images.reversed() + other))) {
      givenJson(token, form)
        .put("/v3/recipe-drafts/$draftId")
        .then()
        .statusCode(400)
        .body("message", containsString(other))
    }

    assertThat(draftImages(draftId)).isEqualTo(images)
  }

  private fun createDraftWithImages(count: Int): Pair<String, List<String>> {
    val draftId = createDraft(token)
    fillDraft(token, draftId)
    return draftId to List(count) { uploadDraftImage(token, draftId) }
  }

  /** Checks that the index is the position. The list of images is also available on its own. */
  private fun draftImages(draftId: String): List<String> =
    getDraft(token, draftId).getList<String>("files.id").also {
      assertThat(getDraft(token, draftId).getList<Int>("files.index"))
        .isEqualTo(it.indices.toList())
      assertThat(
          getJson(token, "/v3/recipe-drafts/$draftId/files?pageSize=-1").getList<String>("data.id"),
        )
        .isEqualTo(it)
    }

  private fun recipeImages(recipeId: String): List<String> =
    getRecipe(token, recipeId).getList<String>("files.id").also {
      assertThat(getRecipe(token, recipeId).getList<Int>("files.index"))
        .isEqualTo(it.indices.toList())
      assertThat(
          getJson(token, "/v3/recipes/$recipeId/files?pageSize=-1").getList<String>("data.id"),
        )
        .isEqualTo(it)
    }

  private fun coverPosition(recipeId: String): Int =
    recipeImages(recipeId).indexOf(getRecipe(token, recipeId).getString("cover.id"))
}
