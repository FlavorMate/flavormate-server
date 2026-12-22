/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.models

import de.flavormate.shared.models.api.PageableDto
import io.quarkus.hibernate.orm.panache.kotlin.PanacheQuery
import io.quarkus.panache.common.Page
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@Suppress("UNCHECKED_CAST")
class PageableDtoTest {
  private val page = Page.of(1, 2)

  private val dataQuery =
    (mock(PanacheQuery::class.java) as PanacheQuery<String>).also {
      `when`(it.page(page)).thenReturn(it)
      `when`(it.list()).thenReturn(listOf("a", "b"))
      `when`(it.count()).thenReturn(5)
    }

  @Test
  fun `maps the data and describes the page`() {
    val result = PageableDto.fromQuery(dataQuery, page) { it.uppercase() }

    assertThat(result.data).containsExactly("A", "B")
    assertThat(result.metadata)
      .isEqualTo(
        PageableDto.Metadata(totalElements = 5, pageSize = 2, currentPage = 2, totalPages = 3),
      )
  }

  @Test
  fun `prefers the count query`() {
    val countQuery = mock(PanacheQuery::class.java) as PanacheQuery<Long>
    `when`(countQuery.firstResult()).thenReturn(4)

    val result = PageableDto.fromQuery(dataQuery, page, countQuery) { it }

    assertThat(result.metadata.totalElements).isEqualTo(4)
    assertThat(result.metadata.totalPages).isEqualTo(2)
  }
}
