/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.utils

import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import io.quarkus.test.junit.QuarkusTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@QuarkusTest
class DatabaseUtilsTest {
  @Test
  fun `batchedRun visits every page`() {
    val query = createQuery()
    `when`(query.page(1, 10)).thenReturn(query)
    `when`(query.list()).thenReturn(listOf("a", "b"), listOf("c"))
    `when`(query.hasNextPage()).thenReturn(true, false)
    val visited = mutableListOf<String>()

    DatabaseUtils.batchedRun(query) { items, _ -> visited.addAll(items) }

    assertThat(visited).containsExactly("a", "b", "c")
  }

  @Test
  fun `batchedRunSingle continues after a failure`() {
    // "bad" can't be processed and therefore stays in the result
    val query = createQuery()
    `when`(query.list())
      .thenReturn(listOf("bad", "a"), listOf("bad", "b"), listOf("bad"), emptyList())
    val processed = mutableListOf<String>()

    DatabaseUtils.batchedRunSingle(query) { item, _ ->
      check(item != "bad")
      processed.add(item)
    }

    assertThat(processed).containsExactly("a", "b")
  }

  @Test
  fun `batchedRunSingle stops if nothing can be processed`() {
    val query = createQuery()
    // The items would be returned forever, the empty list only ends the test if it retries them
    val items = listOf("a", "b")
    `when`(query.list()).thenReturn(items, items, items, emptyList())
    var attempts = 0

    DatabaseUtils.batchedRunSingle(query) { _, _ ->
      attempts++
      error("always fails")
    }

    assertThat(attempts).isEqualTo(2)
  }

  @Suppress("UNCHECKED_CAST")
  private fun createQuery(): PanacheQuery<String> {
    val query = mock(PanacheQuery::class.java) as PanacheQuery<String>
    `when`(query.page(0, 10)).thenReturn(query)
    return query
  }
}
