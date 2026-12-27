/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.features.tag

import de.flavormate.core.cron.TagCron
import de.flavormate.features.tag.daos.models.TagEntity
import de.flavormate.features.tag.repositories.TagRepository
import de.flavormate.testing.TestAccounts
import de.flavormate.testing.createRecipe
import de.flavormate.testing.createRecipeWithImage
import de.flavormate.testing.getJson
import de.flavormate.testing.getRecipe
import de.flavormate.testing.login
import de.flavormate.testing.newId
import io.quarkus.narayana.jta.QuarkusTransaction
import io.quarkus.test.junit.QuarkusTest
import jakarta.inject.Inject
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@QuarkusTest
class TagTest {
  @Inject lateinit var accounts: TestAccounts

  @Inject lateinit var tagRepository: TagRepository

  @Inject lateinit var tagCron: TagCron

  private lateinit var token: String

  @BeforeEach
  fun createAccount() {
    token = login(accounts.create()).access
  }

  @Test
  fun `recipes with the same tag share it`() {
    val label = "tag-${newId()}"
    val recipes = List(2) { createRecipe(token, tags = listOf(label.uppercase())) }

    val found = getJson(token, "/v3/tags/search?query=${label.uppercase()}")

    assertThat(found.getList<String>("data.label")).containsExactly(label)
    assertThat(found.getInt("data[0].recipeCount")).isEqualTo(2)
    val tagId = found.getString("data[0].id")
    assertThat(getJson(token, "/v3/tags/$tagId/recipes").getList<String>("data.id"))
      .containsExactlyInAnyOrderElementsOf(recipes)
  }

  @Test
  fun `the tag job removes unused tags and cleans labels`() {
    val suffix = newId()
    val recipeId = createRecipe(token, tags = listOf("used-$suffix"))
    val tagId = getRecipe(token, recipeId).getString("tags[0].id")
    val unusedId =
      QuarkusTransaction.requiringNew().call {
        tagRepository.findById(tagId)!!.label = "Used & $suffix"
        TagEntity.create("unused-$suffix").also { tagRepository.persist(it) }.id
      }

    tagCron.run()

    assertThat(tagRepository.count("id = ?1", unusedId)).isZero()
    assertThat(getRecipe(token, recipeId).getList<String>("tags.label"))
      .containsExactly("used-$suffix")
  }

  @Test
  fun `the tag job merges tags with the same name`() {
    val suffix = newId()
    val both = createRecipe(token, tags = listOf("a-$suffix", "b-$suffix"))
    val second = createRecipeWithImage(token, tags = listOf("b-$suffix"))
    val third = createRecipe(token, tags = listOf("c-$suffix"))
    val nameless = createRecipe(token, tags = listOf("d-$suffix"))
    val names = mapOf("b" to "A & $suffix", "c" to "a-$suffix", "d" to "&")
    QuarkusTransaction.requiringNew().run {
      for ((name, label) in names) tagRepository.findByLabel("$name-$suffix")!!.label = label
    }

    tagCron.run()

    val tag = getJson(token, "/v3/tags/search?query=$suffix").getList<Map<String, Any?>>("data")
    assertThat(tag.map { it["label"] }).containsExactly("a-$suffix")
    assertThat(
        getJson(token, "/v3/tags/${tag.single()["id"]}/recipes").getList<String>("data.id"),
      )
      .containsExactlyInAnyOrder(both, second, third)
    // Only the second recipe has an image
    assertThat(tag.single()["cover"].toString()).contains(second)
    assertThat(getRecipe(token, both).getList<Any>("tags")).hasSize(1)
    assertThat(getRecipe(token, nameless).getList<Any>("tags")).isEmpty()
  }
}
