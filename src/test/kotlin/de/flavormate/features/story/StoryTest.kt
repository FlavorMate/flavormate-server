/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.story

import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_PASSWORD
import de.flavormate.testing.IsolatedEnvironmentResource.Companion.ADMIN_USERNAME
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.awaitLiveUpdate
import de.flavormate.testing.createRecipe
import de.flavormate.testing.getJson
import de.flavormate.testing.givenJson
import de.flavormate.testing.givenToken
import de.flavormate.testing.login
import de.flavormate.testing.uniqueLabel
import io.quarkus.test.junit.QuarkusTest
import io.quarkus.test.junit.QuarkusTestProfile
import io.quarkus.test.junit.TestProfile
import jakarta.inject.Inject
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Stories are disabled in all other tests */
class StoriesEnabled : QuarkusTestProfile {
  override fun getConfigOverrides() = mapOf("flavormate.features.story.enabled" to "true")
}

@QuarkusTest
@TestProfile(StoriesEnabled::class)
class StoryTest {
  @Inject lateinit var accounts: TestAccounts

  private lateinit var token: String

  private lateinit var otherToken: String

  private lateinit var storyId: String

  @BeforeEach
  fun createAccounts() {
    token = login(accounts.create()).access
    otherToken = login(accounts.create()).access
  }

  @Test
  fun `publishing a draft creates a story`() {
    val recipeId = createRecipe(token)
    val label = uniqueLabel("Story")
    val draftId = createDraft()
    updateDraft(draftId, "label" to label, "content" to "Once upon a time", "recipe" to recipeId)

    val storyId = publish(draftId)

    val story = getJson(otherToken, "/v3/stories/$storyId")
    assertThat(story.getString("label")).isEqualTo(label)
    assertThat(story.getString("content")).isEqualTo("Once upon a time")
    assertThat(story.getString("recipe.id")).isEqualTo(recipeId)
    assertThat(getJson(otherToken, "/v3/stories/search?query=$label").getList<String>("data.id"))
      .containsExactly(storyId)
    givenToken(token).get("/v3/story-drafts/$draftId").then().statusCode(404)
  }

  @Test
  fun `clients are notified after a story was published or deleted`() {
    val draftId = createDraft()
    updateDraft(
      draftId,
      "label" to "Story",
      "content" to "Once upon a time",
      "recipe" to createRecipe(token),
    )

    fun status(path: String) = givenToken(token).get(path).statusCode

    // The draft is deleted when it is published
    val published =
      awaitLiveUpdate(
        token,
        "/v3/websocket/common",
        onMessage = { status("/v3/story-drafts/$draftId") },
      ) {
        storyId = publish(draftId)
      }
    val deleted =
      awaitLiveUpdate(
        token,
        "/v3/websocket/common",
        onMessage = { status("/v3/stories/$storyId") },
      ) {
        givenToken(token).delete("/v3/stories/$storyId").then().statusCode(204)
      }

    assertThat(published).isEqualTo("NewStories" to 404)
    assertThat(deleted).isEqualTo("NewStories" to 404)
  }

  @Test
  fun `a search needs a term`() {
    givenToken(token).get("/v3/stories/search").then().statusCode(400)
  }

  @Test
  fun `incomplete drafts can't be published`() {
    val draftId = createDraft()

    givenToken(token).post("/v3/story-drafts/$draftId").then().statusCode(400)
  }

  @Test
  fun `drafts keep fields that are not sent and clear null`() {
    val draftId = createDraft()
    updateDraft(draftId, "label" to "Label", "content" to "Content")
    updateDraft(draftId, "content" to null)

    val draft = getJson(token, "/v3/story-drafts/$draftId")
    assertThat(draft.getString("label")).isEqualTo("Label")
    assertThat(draft.getString("content")).isNull()
  }

  @Test
  fun `editing updates the same story`() {
    val storyId = createStory()
    val draftId = edit(storyId)
    assertThat(edit(storyId)).isEqualTo(draftId)
    updateDraft(draftId, "label" to "Changed")

    assertThat(publish(draftId)).isEqualTo(storyId)

    val story = getJson(token, "/v3/stories/$storyId")
    assertThat(story.getString("label")).isEqualTo("Changed")
    assertThat(story.getString("content")).isEqualTo("Content")
  }

  @Test
  fun `stories and drafts can only be changed by their owner`() {
    val storyId = createStory()
    val draftId = createDraft()

    givenToken(otherToken).post("/v3/stories/$storyId").then().statusCode(403)
    givenToken(otherToken).delete("/v3/stories/$storyId").then().statusCode(403)
    givenToken(otherToken).get("/v3/story-drafts/$draftId").then().statusCode(403)
    givenJson(otherToken, mapOf("label" to "x"))
      .put("/v3/story-drafts/$draftId")
      .then()
      .statusCode(403)
    givenToken(otherToken).post("/v3/story-drafts/$draftId").then().statusCode(403)
    givenToken(otherToken).delete("/v3/story-drafts/$draftId").then().statusCode(403)
    assertThat(getJson(otherToken, "/v3/story-drafts").getList<Any>("data")).isEmpty()

    givenToken(token).delete("/v3/stories/$storyId").then().statusCode(204)
    givenToken(token).get("/v3/stories/$storyId").then().statusCode(404)
  }

  @Test
  fun `stories are deleted with their recipe`() {
    val recipeId = createRecipe(token)
    val storyId = createStory(recipeId)

    givenToken(token).delete("/v3/recipes/$recipeId").then().statusCode(204)

    givenToken(token).get("/v3/stories/$storyId").then().statusCode(404)
  }

  @Test
  fun `everybody edits a story in their own draft`() {
    val storyId = createStory()
    val adminDraftId = edit(storyId, adminToken())

    val draftId = edit(storyId)

    assertThat(draftId).isNotEqualTo(adminDraftId)
    updateDraft(draftId, "label" to "Changed")
    assertThat(publish(draftId)).isEqualTo(storyId)
    assertThat(edit(storyId, adminToken())).isEqualTo(adminDraftId)
  }

  @Test
  fun `stories belong to the owner of the draft`() {
    val draftId = createDraft()
    updateDraft(
      draftId,
      "label" to "Label",
      "content" to "Content",
      "recipe" to createRecipe(token),
    )
    val owner = getJson(token, "/v3/story-drafts/$draftId").getString("ownedBy.id")

    val storyId = publish(draftId, adminToken())

    assertThat(getJson(token, "/v3/stories/$storyId").getString("ownedBy.id")).isEqualTo(owner)
  }

  private fun adminToken() = login(ADMIN_USERNAME, ADMIN_PASSWORD).access

  private fun createDraft(): String =
    givenToken(token).post("/v3/story-drafts").then().statusCode(200).extract().asString()

  private fun updateDraft(
    id: String,
    vararg changes: Pair<String, String?>,
  ) {
    givenJson(token, mapOf(*changes)).put("/v3/story-drafts/$id").then().statusCode(204)
  }

  private fun publish(
    draftId: String,
    token: String = this.token,
  ): String =
    givenToken(token).post("/v3/story-drafts/$draftId").then().statusCode(200).extract().asString()

  private fun edit(
    storyId: String,
    token: String = this.token,
  ): String =
    givenToken(token).post("/v3/stories/$storyId").then().statusCode(200).extract().asString()

  private fun createStory(recipeId: String = createRecipe(token)): String {
    val draftId = createDraft()
    updateDraft(draftId, "label" to "Label", "content" to "Content", "recipe" to recipeId)
    return publish(draftId)
  }

  @Test
  fun `unknown recipes are rejected and keep the current one`() {
    val recipeId = createRecipe(token)
    val draftId = createDraft()
    updateDraft(draftId, "recipe" to recipeId)

    givenJson(token, mapOf("recipe" to "unknown"))
      .put("/v3/story-drafts/$draftId")
      .then()
      .statusCode(400)

    assertThat(getJson(token, "/v3/story-drafts/$draftId").getString("recipe.id"))
      .isEqualTo(recipeId)
  }

  @Test
  fun `stories need a title and a text`() {
    val draftId = createDraft()
    updateDraft(draftId, "label" to " ", "content" to "", "recipe" to createRecipe(token))

    givenToken(token).post("/v3/story-drafts/$draftId").then().statusCode(400)
  }

  @Test
  fun `changes of somebody else are not overwritten by accident`() {
    val storyId = createStory()
    val draftId = edit(storyId)
    updateDraft(draftId, "label" to "Changed by the owner")
    publish(edit(storyId, adminToken()), adminToken())

    givenToken(token).post("/v3/story-drafts/$draftId").then().statusCode(409)
    assertThat(getJson(token, "/v3/stories/$storyId").getString("label")).isEqualTo("Label")

    givenToken(token).post("/v3/story-drafts/$draftId?force=true").then().statusCode(200)
    assertThat(getJson(token, "/v3/stories/$storyId").getString("label"))
      .isEqualTo("Changed by the owner")
  }

  @Test
  fun `of two different drafts published at the same time only one wins`() {
    val storyId = createStory()
    val adminToken = adminToken()
    val drafts = listOf(token to edit(storyId), adminToken to edit(storyId, adminToken))
    // The stories get another recipe, too
    for ((token, draftId) in drafts) {
      givenJson(token, mapOf("recipe" to createRecipe(token)))
        .put("/v3/story-drafts/$draftId")
        .then()
        .statusCode(204)
    }

    val statuses =
      Executors.newFixedThreadPool(2).use { executor ->
        drafts
          .map { (token, draftId) ->
            executor.submit(
              Callable { givenToken(token).post("/v3/story-drafts/$draftId").statusCode },
            )
          }
          .map { it.get() }
      }

    assertThat(statuses).containsExactlyInAnyOrder(200, 409)
  }

  @Test
  fun `drafts can be changed several times at the same time`() {
    val draftId = createDraft()
    val labels = List(8) { "Label $it" }

    val statuses =
      Executors.newFixedThreadPool(labels.size).use { executor ->
        labels
          .map { label ->
            executor.submit(
              Callable {
                givenJson(token, mapOf("label" to label))
                  .put("/v3/story-drafts/$draftId")
                  .statusCode
              },
            )
          }
          .map { it.get() }
      }

    assertThat(statuses).containsOnly(204)
    assertThat(getJson(token, "/v3/story-drafts/$draftId").getString("label")).isIn(labels)
  }
}
