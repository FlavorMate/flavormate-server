/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.models.api

import de.flavormate.exceptions.FBadRequestException
import de.flavormate.shared.enums.SearchOrderBy
import io.quarkus.panache.common.Page
import io.quarkus.panache.common.Sort
import org.jboss.resteasy.reactive.RestQuery

/**
 * The query parameters of all list endpoints. A [pageSize] of `0` or less returns everything.
 *
 * [page] starts at `0`, while [PageableDto.Metadata.currentPage] in the response starts at `1`.
 */
data class Pagination(
  @RestQuery("page") var page: Int = 0,
  @RestQuery("pageSize") var pageSize: Int = 6,
  @RestQuery("orderBy") var orderBy: SearchOrderBy? = null,
  @RestQuery("orderDirection") var orderDirection: Sort.Direction? = null,
) {
  /**
   * Translates the requested order into a column.
   *
   * @param map The allowed columns, see [de.flavormate.shared.constants.AllowedSorts]. Anything
   *   else is ignored, because the column name becomes part of the query.
   * @param default The order if none was requested
   */
  fun sortRequest(
    map: Map<SearchOrderBy, String>,
    default: Sort = Sort.empty(),
  ): Sort {
    if (map.containsKey(orderBy)) {
      // Used to enable case-insensitive sorting
      // This is only allowed on String values
      val column =
        when (orderBy) {
          SearchOrderBy.CreatedOn -> map[orderBy]!!
          SearchOrderBy.ExpiresAt -> map[orderBy]!!
          SearchOrderBy.LastActivity -> map[orderBy]!!
          SearchOrderBy.Visible -> map[orderBy]!!
          SearchOrderBy.Revoked -> map[orderBy]!!
          else -> "lower(${map[orderBy]!!})"
        }
      return Sort.by(column, orderDirection ?: Sort.Direction.Ascending).disableEscaping()
    }

    return default
  }

  val pageRequest: Page
    get() {
      if (pageSize <= 0) return Page.ofSize(Integer.MAX_VALUE)

      // The database gets the index of the first row, which has to be a positive integer as well
      if (page < 0 || page.toLong() * pageSize > Integer.MAX_VALUE) {
        throw FBadRequestException("'page' is out of range")
      }

      return Page.of(page, pageSize)
    }
}
