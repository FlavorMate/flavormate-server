/* Licensed under AGPLv3 2024 - 2026 */
package de.flavormate.shared.constants

import de.flavormate.shared.enums.SearchOrderBy
import io.quarkus.panache.common.Sort

object AllowedSorts {
  val accounts =
    mapOf(
      SearchOrderBy.CreatedOn to "a.createdOn",
      SearchOrderBy.DisplayName to "a.displayName",
      SearchOrderBy.Username to "a.username",
    )

  val adminAccounts =
    mapOf(
      SearchOrderBy.CreatedOn to "a.createdOn",
      SearchOrderBy.DisplayName to "a.displayName",
      SearchOrderBy.Username to "a.username",
      SearchOrderBy.LastActivity to "lastModifiedOn",
    )

  val books =
    mapOf(
      SearchOrderBy.Label to "b.label",
      SearchOrderBy.CreatedOn to "b.createdOn",
      SearchOrderBy.Visible to "b.visible",
    )
  val categories = mapOf(SearchOrderBy.Label to "l.value")
  val categoryGroups = mapOf(SearchOrderBy.Label to "l.value")

  val files = mapOf(SearchOrderBy.CreatedOn to "f.createdOn")

  /** The order chosen by the user */
  val filesDefault: Sort = Sort.by("f.index", "f.createdOn").disableEscaping()

  val highlights = mapOf(SearchOrderBy.CreatedOn to "h.date")

  val oidc = mapOf(SearchOrderBy.CreatedOn to "m.createdOn", SearchOrderBy.Label to "p.label")

  val recipes = mapOf(SearchOrderBy.Label to "r.label", SearchOrderBy.CreatedOn to "r.createdOn")

  val recipeDrafts =
    mapOf(SearchOrderBy.CreatedOn to "r.createdOn", SearchOrderBy.Label to "r.label")

  val sessions =
    mapOf(
      SearchOrderBy.CreatedOn to "createdOn",
      SearchOrderBy.ExpiresAt to "expiresAt",
      SearchOrderBy.Revoked to "revoked",
    )

  val stories = mapOf(SearchOrderBy.Label to "s.label", SearchOrderBy.CreatedOn to "s.createdOn")

  val storyDrafts =
    mapOf(SearchOrderBy.CreatedOn to "s.createdOn", SearchOrderBy.Label to "s.label")

  val tags = mapOf(SearchOrderBy.Label to "t.label")

  val tokens =
    mapOf(
      SearchOrderBy.CreatedOn to "issuedAt",
      SearchOrderBy.ExpiresAt to "expiredAt",
      SearchOrderBy.Revoked to "revoked",
    )

  val units = mapOf(SearchOrderBy.Label to "u.labelSg")
}
