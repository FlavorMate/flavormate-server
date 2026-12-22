/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.models

import de.flavormate.shared.enums.SearchOrderBy
import de.flavormate.shared.models.api.Pagination
import io.quarkus.panache.common.Sort
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class PaginationTest {
  private val allowed =
    mapOf(SearchOrderBy.Label to "r.label", SearchOrderBy.CreatedOn to "r.createdOn")

  @Test
  fun `sorts text case insensitive and ascending by default`() {
    val column = Pagination(orderBy = SearchOrderBy.Label).sortRequest(allowed).columns.single()

    assertThat(column.name).isEqualTo("lower(r.label)")
    assertThat(column.direction).isEqualTo(Sort.Direction.Ascending)
  }

  @Test
  fun `sorts dates by their value`() {
    val column =
      Pagination(orderBy = SearchOrderBy.CreatedOn, orderDirection = Sort.Direction.Descending)
        .sortRequest(allowed)
        .columns
        .single()

    assertThat(column.name).isEqualTo("r.createdOn")
    assertThat(column.direction).isEqualTo(Sort.Direction.Descending)
  }

  @Test
  fun `ignores columns that are not allowed`() {
    assertThat(Pagination(orderBy = SearchOrderBy.Username).sortRequest(allowed).columns).isEmpty()
    assertThat(Pagination().sortRequest(allowed).columns).isEmpty()
  }

  @Test
  fun `returns everything for a page size of zero`() {
    assertThat(Pagination(page = 2, pageSize = 5).pageRequest.index).isEqualTo(2)
    assertThat(Pagination(page = 2, pageSize = 5).pageRequest.size).isEqualTo(5)
    assertThat(Pagination(pageSize = 0).pageRequest.size).isEqualTo(Int.MAX_VALUE)
  }
}
